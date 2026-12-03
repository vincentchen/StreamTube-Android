package app.streamtube.android.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class GoogleUser(
    val id: String,
    val name: String,
    val email: String,
    val avatar: String,
)

data class GoogleAuthState(
    val user: GoogleUser? = null,
    val busy: Boolean = false,
    val error: String? = null,
)

/**
 * Google sign-in for reading the user's YouTube subscriptions.
 *
 * Only the read-only YouTube scope is requested. The access token is kept in
 * memory and never written to disk.
 */
class GoogleAuthManager(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(GoogleAuthState())
    val state: StateFlow<GoogleAuthState> = _state.asStateFlow()

    private var account: GoogleSignInAccount? = null
    private var cachedToken: String? = null
    private var tokenExpiresAt = 0L

    init {
        scope.launch {
            runCatching { client().silentSignIn().await() }
                .onSuccess { signedIn -> setAccount(signedIn) }
        }
    }

    fun signInIntent(): Intent = client().signInIntent

    fun handleSignInResult(data: Intent?) {
        if (data == null) {
            _state.update { it.copy(busy = false, error = "Sign-in was cancelled.") }
            return
        }
        scope.launch {
            _state.update { it.copy(busy = true, error = null) }
            runCatching { GoogleSignIn.getSignedInAccountFromIntent(data).await() }
                .onSuccess { signedIn -> setAccount(signedIn) }
                .onFailure { error ->
                    _state.update {
                        it.copy(busy = false, error = signInError(error))
                    }
                }
        }
    }

    fun signOut() {
        scope.launch {
            runCatching { client().signOut().await() }
            account = null
            cachedToken = null
            tokenExpiresAt = 0L
            _state.value = GoogleAuthState()
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    suspend fun accessToken(): String? {
        val signedIn = account ?: return null
        val now = System.currentTimeMillis()
        cachedToken?.let { token ->
            if (now < tokenExpiresAt) return token
        }
        val androidAccount = signedIn.account
            ?: Account(signedIn.email.orEmpty(), "com.google")
        return withContext(Dispatchers.IO) {
            runCatching {
                GoogleAuthUtil.getToken(appContext, androidAccount, "oauth2:$YOUTUBE_SCOPE")
            }.onSuccess { token ->
                cachedToken = token
                tokenExpiresAt = System.currentTimeMillis() + 50 * 60 * 1000L
                _state.update { it.copy(error = null) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        error = "Google authorization expired. Sign in again to refresh access.",
                    )
                }
            }.getOrNull()
        }
    }

    private fun setAccount(signedIn: GoogleSignInAccount) {
        account = signedIn
        cachedToken = null
        tokenExpiresAt = 0L
        _state.value = GoogleAuthState(
            user = GoogleUser(
                id = signedIn.id.orEmpty(),
                name = signedIn.displayName.orEmpty(),
                email = signedIn.email.orEmpty(),
                avatar = signedIn.photoUrl?.toString().orEmpty(),
            ),
        )
    }

    private fun client(): GoogleSignInClient = GoogleSignIn.getClient(
        appContext,
        GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestEmail()
            .requestProfile()
            .requestScopes(Scope(YOUTUBE_SCOPE))
            .build(),
    )

    private fun signInError(error: Throwable): String {
        val apiError = error as? ApiException
        return when (apiError?.statusCode) {
            12501 -> "Sign-in was cancelled."
            12500 -> "Google sign-in failed. Check that the app's package and SHA-1 are registered in Google Cloud."
            12502 -> "Already signed in."
            7 -> "No network connection."
            else -> error.message ?: "Google sign-in failed."
        }
    }

    companion object {
        const val YOUTUBE_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"
    }
}
