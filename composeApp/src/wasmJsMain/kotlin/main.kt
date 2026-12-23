import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.window.ComposeViewport
import app.cash.sqldelight.async.coroutines.awaitCreate
import app.cash.sqldelight.db.SqlDriver
import auth.jsFirebaseInit
import config.AppConfig
import config.FirebaseWebConfig
import data.core.database.LexiconDatabase
import data.notification.remote.model.Platform
import di.appModule
import di.wasmJsPlatformModule
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import lexicon.design_system.generated.resources.Res
import lexicon.design_system.generated.resources.noto_sans_medium
import lexicon.design_system.generated.resources.noto_sans_regular
import org.jetbrains.compose.resources.preloadFont
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.w3c.dom.url.URLSearchParams
import presentation.navigation.AppLinkHandler

/** Our addresses pass Firebase's sign-in pages through, so sign-in stays on the address the page was opened on. */
private fun firebaseAuthDomain(): String =
    window.location.host.takeIf { it.endsWith(".alirezaiyan.com") } ?: FirebaseWebConfig.AUTH_DOMAIN

fun main() {
    jsFirebaseInit(
        apiKey = FirebaseWebConfig.API_KEY,
        authDomain = firebaseAuthDomain(),
        projectId = FirebaseWebConfig.PROJECT_ID
    )

    startKoin {
        modules(
            appModule(
                backendUrl = AppConfig.VOKAB_BACKEND_URL,
                platform = Platform.WEB
            ),
            wasmJsPlatformModule()
        )
    }

    openAddress()

    MainScope().launch {
        val driver = GlobalContext.get().get<SqlDriver>()
        LexiconDatabase.Schema.awaitCreate(driver)

        val root = document.getElementById("root") ?: return@launch
        ComposeViewport(root) {
            val fontRegular by preloadFont(Res.font.noto_sans_regular, FontWeight.Normal)
            val fontMedium by preloadFont(Res.font.noto_sans_medium, FontWeight.Medium)
            // Downloaded isn't enough: the resolver has to know the fonts before it can fall back to them
            // for scripts the app fonts lack (Persian, Japanese, Korean, Chinese)
            val resolver = LocalFontFamilyResolver.current
            var fontsReady by remember { mutableStateOf(false) }
            LaunchedEffect(fontRegular, fontMedium) {
                val fallback = listOfNotNull(fontRegular, fontMedium)
                if (fallback.size == 2) {
                    resolver.preload(FontFamily(fallback))
                    fontsReady = true
                }
            }

            if (fontsReady) {
                presentation.ui.LexiconApp()
                LaunchedEffect(Unit) { jsHideLoader() }
            }
        }
    }
}

/**
 * What the address asks for: a tab ("/words"), or a link handed over by a shared page ("/?open=/l/…").
 * The address goes back to the plain one, so a reload doesn't open it again.
 */
private fun openAddress() {
    val link = URLSearchParams(window.location.search.toJsString()).get("open") ?: window.location.pathname
    if (link == "/" || link.endsWith(".html")) return
    GlobalContext.get().get<AppLinkHandler>().open(link)
    window.history.replaceState(null, "", "/")
}

private fun jsHideLoader(): JsAny? =
    js("window._hideLoader && window._hideLoader()")
