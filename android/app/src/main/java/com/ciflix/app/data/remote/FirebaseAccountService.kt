package com.ciflix.app.data.remote

import android.util.Base64
import com.google.android.gms.tasks.Task
import com.google.firebase.auth.AuthResult
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import java.nio.charset.StandardCharsets
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Firebase account and per-user cloud data access.
 *
 * Phone OTP verification is intentionally handled by an Activity-bound flow,
 * because Firebase PhoneAuthProvider requires an Activity for reCAPTCHA/SMS verification.
 */
@Singleton
class FirebaseAccountService @Inject constructor(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) {
    val currentUser: FirebaseUser?
        get() = auth.currentUser

    fun registerWithEmail(
        displayName: String,
        email: String,
        password: String
    ): Task<Void> {
        return auth.createUserWithEmailAndPassword(email.trim(), password)
            .continueWithTask { authTask ->
                val user = authTask.result?.user
                    ?: throw IllegalStateException("Firebase did not return a user.")
                val profile = hashMapOf<String, Any?>(
                    "displayName" to displayName.trim(),
                    "email" to user.email,
                    "phone" to user.phoneNumber,
                    "photoUrl" to user.photoUrl?.toString(),
                    "createdAt" to System.currentTimeMillis()
                )
                firestore.collection(USERS)
                    .document(user.uid)
                    .set(profile)
            }
    }

    fun signInWithEmail(email: String, password: String): Task<AuthResult> =
        auth.signInWithEmailAndPassword(email.trim(), password)

    fun sendPasswordReset(email: String): Task<Void> =
        auth.sendPasswordResetEmail(email.trim())

    fun sendEmailVerification(): Task<Void> {
        val user = auth.currentUser
            ?: throw IllegalStateException("Sign in before requesting email verification.")
        return user.sendEmailVerification()
    }

    fun updateProfile(
        displayName: String? = null,
        phone: String? = null,
        photoUrl: String? = null
    ): Task<Void> {
        val uid = requireUid()
        val updates = buildMap<String, Any?> {
            displayName?.let { put("displayName", it.trim()) }
            phone?.let { put("phone", it) }
            photoUrl?.let { put("photoUrl", it) }
        }
        if (updates.isEmpty()) return com.google.android.gms.tasks.Tasks.forResult(null)
        return firestore.collection(USERS).document(uid).update(updates)
    }

    fun saveWatchProgress(
        mediaKey: String,
        mediaId: String,
        title: String,
        posterUrl: String?,
        episodeId: String?,
        season: Int?,
        episode: Int?,
        episodeTitle: String?,
        positionMs: Long,
        durationMs: Long,
        updatedAtEpochMs: Long
    ): Task<Void> {
        val uid = requireUid()
        val data = hashMapOf<String, Any?>(
            "mediaId" to mediaId,
            "title" to title,
            "posterUrl" to posterUrl,
            "episodeId" to episodeId,
            "season" to season,
            "episode" to episode,
            "episodeTitle" to episodeTitle,
            "positionMs" to positionMs.coerceAtLeast(0L),
            "durationMs" to durationMs.coerceAtLeast(0L),
            "updatedAtEpochMs" to updatedAtEpochMs
        )
        return userCollection(uid, WATCH_HISTORY)
            .document(safeDocumentId(mediaKey))
            .set(data)
    }

    fun setFavorite(
        mediaId: String,
        title: String,
        posterUrl: String?,
        type: String,
        isFavorite: Boolean
    ): Task<Void> {
        val uid = requireUid()
        val ref = userCollection(uid, FAVORITES).document(safeDocumentId(mediaId))
        if (!isFavorite) return ref.delete()
        return ref.set(
            mapOf(
                "mediaId" to mediaId,
                "title" to title,
                "posterUrl" to posterUrl,
                "type" to type
            )
        )
    }

    fun setWatchLater(
        mediaId: String,
        title: String,
        posterUrl: String?,
        type: String,
        isWatchLater: Boolean
    ): Task<Void> {
        val uid = requireUid()
        val ref = userCollection(uid, WATCHLIST).document(safeDocumentId(mediaId))
        if (!isWatchLater) return ref.delete()
        return ref.set(
            mapOf(
                "mediaId" to mediaId,
                "title" to title,
                "posterUrl" to posterUrl,
                "type" to type
            )
        )
    }

    fun signOut() = auth.signOut()

    private fun requireUid(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    private fun userCollection(uid: String, collection: String) =
        firestore.collection(USERS).document(uid).collection(collection)

    private fun safeDocumentId(value: String): String =
        Base64.encodeToString(
            value.toByteArray(StandardCharsets.UTF_8),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

    private companion object {
        const val USERS = "users"
        const val WATCH_HISTORY = "watchHistory"
        const val FAVORITES = "favorites"
        const val WATCHLIST = "watchlist"
    }
}
