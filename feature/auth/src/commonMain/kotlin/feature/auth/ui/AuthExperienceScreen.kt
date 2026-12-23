package feature.auth.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import components.LexiconLogo
import components.StatNumber
import components.animation.staggeredFadeSlide
import components.toast.ToastHost
import components.toast.rememberToastState
import events.OnEvents
import expects.BackHandler
import expects.OverrideSystemBars
import expects.openUrl
import feature.auth.AuthEffect
import feature.auth.AuthPhase
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import lexicon.resources.generated.resources.Res
import lexicon.resources.generated.resources.app_name
import lexicon.resources.generated.resources.back
import lexicon.resources.generated.resources.passkey_none_on_device
import lexicon.resources.generated.resources.passkey_removed
import lexicon.resources.generated.resources.privacy_policy
import lexicon.resources.generated.resources.save_progress_subtitle
import lexicon.resources.generated.resources.save_progress_words
import lexicon.resources.generated.resources.sign_in_failed
import lexicon.resources.generated.resources.sign_in_with_passkey
import lexicon.resources.generated.resources.sign_in_with_passkey_hint
import lexicon.resources.generated.resources.terms_of_use
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import theme.AppColors
import theme.Theme

private enum class SignInProvider { GOOGLE, APPLE, PASSKEY }

@Composable
fun AuthExperienceScreen(
    phase: AuthPhase,
    onVerifySession: (onComplete: () -> Unit) -> Unit,
    onSessionVerified: () -> Unit,
    onLoginWithGoogle: suspend (String) -> Unit,
    onLoginWithApple: (String, String?, String, String?) -> Unit,
    isLoading: Boolean = false,
    error: String? = null,
    /** Null hides passkey sign-in (the device can't do passkeys). */
    onLoginWithPasskey: (() -> Unit)? = null,
    effects: Flow<AuthEffect> = emptyFlow(),
    /** Words learned before signing in. They take the logo's place, as the reason to sign in. */
    savedWords: List<String> = emptyList(),
    /** Null when there is nowhere to go back to. */
    onBack: (() -> Unit)? = null,
) {
    val motion = Theme.motion
    val toastState = rememberToastState()
    val noPasskeyText = stringResource(Res.string.passkey_none_on_device)
    val passkeyRemovedText = stringResource(Res.string.passkey_removed)
    OnEvents(effects) { effect ->
        when (effect) {
            AuthEffect.NoPasskeyOnDevice -> toastState.show(noPasskeyText)
            AuthEffect.PasskeyRemoved -> toastState.show(passkeyRemovedText)
        }
    }

    var activeProvider by remember { mutableStateOf<SignInProvider?>(null) }
    var firebaseSignInError by remember { mutableStateOf(false) }
    var logoVisible by remember { mutableStateOf(false) }

    val signInFailedText = stringResource(Res.string.sign_in_failed)
    val errorMessage = error ?: if (firebaseSignInError) signInFailedText else null

    LaunchedEffect(Unit) {
        logoVisible = true
        if (phase == AuthPhase.Verifying) {
            val sessionReady = CompletableDeferred<Unit>()
            onVerifySession { sessionReady.complete(Unit) }
            delay(minimumSplashMs)
            sessionReady.await()
            onSessionVerified()
        }
    }

    BackHandler(enabled = onBack != null && !isLoading) { onBack?.invoke() }

    // The backdrop runs behind both bars; opaque bars would cut it into off-colour strips
    OverrideSystemBars(
        statusBarColor = Color.Transparent,
        navigationBarColor = Color.Transparent,
        darkIcons = !isDarkBackground(),
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LoginBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { ToastHost(toastState) },
            topBar = { if (onBack != null) BackArrow(onBack, enabled = !isLoading) },
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (savedWords.isEmpty()) LogoSection(visible = logoVisible) else SavedWords(savedWords)
                }

                AnimatedVisibility(
                    visible = phase == AuthPhase.LoginRequired,
                    enter = slideInVertically(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                        initialOffsetY = { it / 2 },
                    ) + fadeIn(tween(motion.durationMedium2)),
                    exit = fadeOut(tween(motion.durationShort2)),
                ) {
                    SignInCard(
                        errorMessage = errorMessage,
                        isLoading = isLoading,
                        activeProvider = activeProvider,
                        onLoginWithGoogle = { idToken ->
                            activeProvider = SignInProvider.GOOGLE
                            firebaseSignInError = false
                            onLoginWithGoogle(idToken)
                        },
                        onLoginWithApple = { idToken, fullName, userId, authorizationCode ->
                            activeProvider = SignInProvider.APPLE
                            firebaseSignInError = false
                            onLoginWithApple(idToken, fullName, userId, authorizationCode)
                        },
                        onLoginWithPasskey = onLoginWithPasskey?.let { login ->
                            {
                                activeProvider = SignInProvider.PASSKEY
                                firebaseSignInError = false
                                login()
                            }
                        },
                        onGoogleError = { activeProvider = null; firebaseSignInError = true },
                        onAppleError = { activeProvider = null },
                    )
                }

                Spacer(modifier = Modifier.height(Theme.spacing.xl))
            }
        }
    }
}

@Composable
private fun BackArrow(onBack: () -> Unit, enabled: Boolean) {
    IconButton(
        onClick = onBack,
        enabled = enabled,
        modifier = Modifier.statusBarsPadding().padding(Theme.spacing.xxs),
    ) {
        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(Res.string.back))
    }
}

/** What signing in keeps: the count, then the words themselves. */
@Composable
private fun SavedWords(words: List<String>) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
        modifier = Modifier
            .verticalScroll(rememberScrollState())
            .widthIn(max = Theme.dimensions.contentMaxWidth)
            .padding(horizontal = Theme.spacing.lg, vertical = Theme.spacing.md),
    ) {
        Column(
            modifier = Modifier.staggeredFadeSlide(index = 0).semantics(mergeDescendants = true) { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            StatNumber(
                value = words.size,
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                pluralStringResource(Res.plurals.save_progress_words, words.size),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
        }
        Text(
            stringResource(Res.string.save_progress_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.staggeredFadeSlide(index = 1),
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Theme.spacing.xs, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(Theme.spacing.xs),
            modifier = Modifier.staggeredFadeSlide(index = 2),
        ) {
            words.take(MAX_SAVED_WORDS_SHOWN).forEach { word ->
                Text(
                    word,
                    style = Theme.word.row,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(Theme.shapes.pill))
                        .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xxs),
                )
            }
        }
    }
}

private const val MAX_SAVED_WORDS_SHOWN = 10

@Composable
private fun LogoSection(visible: Boolean) {
    val motion = Theme.motion
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.88f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow,
        )
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(motion.durationLong)
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.lg),
        modifier = Modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
            this.alpha = alpha
        }
    ) {
        val appName = stringResource(Res.string.app_name)
        LexiconLogo(size = LogoTileSize)
        Text(
            text = appName.uppercase(),
            style = TextStyle(
                fontSize = 44.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 2.5.sp,
                color = inkColor(),
            ),
        )
    }
}

/** The name and links: dark enough for the tinted backdrop in both themes. */
@Composable
private fun inkColor(): Color = if (isDarkBackground()) AppColors.accentLavender else AppColors.brandInk

@Composable
private fun isDarkBackground(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** The app's plain background: the logo's colours glow behind it, and its wave crosses the screen below. */
@Composable
private fun LoginBackdrop() {
    val dark = isDarkBackground()
    val strength = if (dark) 1.5f else 1f
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .drawBehind {
                val glow = size.minDimension
                drawGlow(
                    AppColors.logoViolet.copy(alpha = 0.26f * strength),
                    center = Offset(size.width * 0.5f, size.height * 0.36f),
                    radius = glow * 0.75f,
                )
                drawGlow(
                    AppColors.logoOrange.copy(alpha = 0.16f),
                    center = Offset(size.width * 0.5f - glow * 0.13f, size.height * 0.41f),
                    radius = glow * 0.38f,
                )
                val wash = Brush.linearGradient(
                    0f to AppColors.logoOrange.copy(alpha = 0.12f),
                    0.45f to AppColors.logoViolet.copy(alpha = 0.1f * strength),
                    1f to AppColors.logoIndigo.copy(alpha = 0.14f * strength),
                    start = Offset(0f, size.height),
                    end = Offset(size.width, size.height * 0.5f),
                )
                drawPath(wave(top = 0.6f), wash)
                drawPath(wave(top = 0.7f), wash)
            }
    )
}

private fun DrawScope.drawGlow(color: Color, center: Offset, radius: Float) {
    drawCircle(Brush.radialGradient(listOf(color, Color.Transparent), center, radius), radius, center)
}

/** Everything under the logo's rising wave; [top] is its middle, as a fraction of the height. */
private fun DrawScope.wave(top: Float) = Path().apply {
    val middle = size.height * top
    val rise = size.height * 0.06f
    val bend = rise * 1.6f
    moveTo(0f, middle + rise)
    cubicTo(size.width * 0.37f, middle + bend, size.width * 0.63f, middle - bend, size.width, middle - rise)
    lineTo(size.width, size.height)
    lineTo(0f, size.height)
    close()
}

private val LogoTileSize = 96.dp

@Composable
private fun SignInCard(
    errorMessage: String?,
    isLoading: Boolean,
    activeProvider: SignInProvider?,
    onLoginWithGoogle: suspend (String) -> Unit,
    onLoginWithApple: (String, String?, String, String?) -> Unit,
    onLoginWithPasskey: (() -> Unit)?,
    onGoogleError: () -> Unit,
    onAppleError: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Theme.spacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(Theme.spacing.md),
    ) {
        AnimatedVisibility(
            visible = errorMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Text(
                text = errorMessage ?: "",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        GoogleSignInContainer(
            onIdToken = onLoginWithGoogle,
            onError = onGoogleError,
            isLoading = isLoading && activeProvider == SignInProvider.GOOGLE,
            modifier = Modifier.fillMaxWidth(),
        )

        AppleSignInButton(
            onSignInSuccess = onLoginWithApple,
            onSignInFailure = { onAppleError() },
            isLoading = isLoading && activeProvider == SignInProvider.APPLE,
            modifier = Modifier.fillMaxWidth(),
        )

        if (onLoginWithPasskey != null) {
            PasskeySignInButton(
                onClick = onLoginWithPasskey,
                isLoading = isLoading && activeProvider == SignInProvider.PASSKEY,
                enabled = !isLoading,
            )
        }

        LegalLinks()
    }
}

/**
 * Quieter than the Google and Apple buttons: it only works for someone who already made a passkey,
 * which the hint under it says.
 */
@Composable
private fun PasskeySignInButton(onClick: () -> Unit, isLoading: Boolean, enabled: Boolean) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PasskeyButton(onClick = onClick, isLoading = isLoading, enabled = enabled)
        Text(
            text = stringResource(Res.string.sign_in_with_passkey_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PasskeyButton(onClick: () -> Unit, isLoading: Boolean, enabled: Boolean) {
    TextButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(Theme.dimensions.buttonHeight),
        colors = ButtonDefaults.textButtonColors(contentColor = inkColor()),
    ) {
        if (isLoading) {
            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        } else {
            Icon(imageVector = Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(Theme.spacing.sm))
            Text(text = stringResource(Res.string.sign_in_with_passkey), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun LegalLinks() {
    Row(
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LegalLink(text = stringResource(Res.string.terms_of_use), url = TERMS_URL)
        Text(
            text = "·",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LegalLink(text = stringResource(Res.string.privacy_policy), url = PRIVACY_URL)
    }
}

@Composable
private fun LegalLink(text: String, url: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        fontWeight = FontWeight.Medium,
        color = inkColor(),
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .clickable { openUrl(url) }
            .padding(horizontal = Theme.spacing.sm, vertical = Theme.spacing.xs),
    )
}

private const val TERMS_URL = "https://alirezaiyan.com/hamava/terms"
private const val PRIVACY_URL = "https://alirezaiyan.com/hamava/privacy"
