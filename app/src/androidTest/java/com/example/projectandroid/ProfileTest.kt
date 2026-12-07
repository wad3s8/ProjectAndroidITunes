package com.example.projectandroid

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import android.os.Build
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.SavedStateHandle
import androidx.test.platform.app.InstrumentationRegistry
import com.example.projectandroid.data.DeviceProfileRepository
import com.example.projectandroid.ui.ProfileScreen
import com.example.projectandroid.ui.ProfileViewModel
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

class ProfileTest {
    @get:Rule val compose = createComposeRule()
    private val context = object : ContextWrapper(InstrumentationRegistry.getInstrumentation().targetContext) {
        override fun getSharedPreferences(name: String, mode: Int) = baseContext.getSharedPreferences("test_$name", mode)
    }

    @Test fun savesFieldsTogetherAndDiscardsNextEdit() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        if (Build.VERSION.SDK_INT >= 33) automation.grantRuntimePermission(context.packageName, "android.permission.POST_NOTIFICATIONS")
        if (Build.VERSION.SDK_INT >= 31) automation.executeShellCommand(
            "appops set ${context.packageName} SCHEDULE_EXACT_ALARM allow").use {
            android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()
        }
        context.getSharedPreferences("profile", Context.MODE_PRIVATE).edit().clear().commit()
        val repository = DeviceProfileRepository(context)
        val model = ProfileViewModel(repository, SavedStateHandle())
        compose.setContent { ProfileScreen(model) }
        compose.onNodeWithContentDescription("Редактировать профиль").performClick()
        compose.onNodeWithText("ФИО").performTextInput("Captain Smollett")
        compose.onNodeWithText("Ссылка на резюме").performTextInput("example.org/cv.pdf")
        compose.onNodeWithContentDescription("Готово").assertIsNotEnabled()
        compose.onNodeWithText("Время любимой пары").performTextInput("25:99")
        compose.onNodeWithContentDescription("Готово").assertIsNotEnabled()
        compose.onNodeWithText("Время любимой пары").performTextReplacement("23:59")
        compose.onNodeWithContentDescription("Выбрать время").performClick()
        androidx.test.espresso.Espresso.onView(androidx.test.espresso.matcher.ViewMatchers.withId(android.R.id.button1))
            .inRoot(androidx.test.espresso.matcher.RootMatchers.isDialog())
            .perform(androidx.test.espresso.action.ViewActions.click())
        compose.onNodeWithText("23:59").assertExists()
        compose.onNodeWithContentDescription("Готово").performClick()
        compose.waitUntil { !model.editing }
        compose.onNodeWithText("Captain Smollett").assertIsDisplayed()
        compose.onNodeWithText("Резюме").assertIsEnabled()
        compose.onNodeWithContentDescription("Редактировать профиль").performClick()
        compose.onNodeWithText("ФИО").performTextReplacement("Draft")
        compose.onNodeWithContentDescription("Назад").performClick()
        val restored = DeviceProfileRepository(context).read()
        assertEquals("Captain Smollett", restored.name)
        assertEquals("https://example.org/cv.pdf", restored.resume)
        assertEquals("23:59", restored.favoriteTime)
    }

    @Test fun cancelledCaptureAfterRecreationReleasesOnlyPendingPhoto() {
        val repository = DeviceProfileRepository(context)
        val state = SavedStateHandle()
        val model = ProfileViewModel(repository, state)
        model.edit()
        val pending = Uri.parse(model.prepareCamera())
        context.contentResolver.openInputStream(pending)!!.close()
        val restored = ProfileViewModel(repository, state)
        restored.cameraResult(false)
        assertEquals(repository.read().avatar, restored.draft.avatar)
        assertThrows(java.io.FileNotFoundException::class.java) {
            context.contentResolver.openInputStream(pending)?.close()
        }
    }
}
