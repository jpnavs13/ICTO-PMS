package com.example.ictopms.data.firebase

import com.example.ictopms.util.NetworkMonitor
import com.google.android.gms.tasks.Task
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.QuerySnapshot
import com.google.firebase.firestore.Source
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Awaits a Firestore write Task without hanging when the device is offline or on poor signal.
 * Firestore's SDK writes to the local disk cache synchronously before returning the Task,
 * so returning early on offline/timeout preserves the write locally for automatic sync.
 */
suspend fun Task<*>.awaitOfflineSafe(timeoutMs: Long = 1_500L) {
    if (!NetworkMonitor.lastKnownOnline) return
    try {
        withTimeoutOrNull(timeoutMs) { await() }
    } catch (e: FirebaseFirestoreException) {
        if (e.code != FirebaseFirestoreException.Code.UNAVAILABLE &&
            e.code != FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        ) {
            throw e
        }
    }
}

suspend fun Query.getOfflineFirst(timeoutMs: Long = 3_000L): QuerySnapshot {
    if (!NetworkMonitor.lastKnownOnline) {
        return get(Source.CACHE).await()
    }
    return try {
        withTimeoutOrNull(timeoutMs) { get(Source.DEFAULT).await() }
            ?: get(Source.CACHE).await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        ) {
            get(Source.CACHE).await()
        } else {
            throw e
        }
    }
}

suspend fun DocumentReference.getOfflineFirst(timeoutMs: Long = 3_000L): DocumentSnapshot {
    if (!NetworkMonitor.lastKnownOnline) {
        return get(Source.CACHE).await()
    }
    return try {
        withTimeoutOrNull(timeoutMs) { get(Source.DEFAULT).await() }
            ?: get(Source.CACHE).await()
    } catch (e: FirebaseFirestoreException) {
        if (e.code == FirebaseFirestoreException.Code.UNAVAILABLE ||
            e.code == FirebaseFirestoreException.Code.DEADLINE_EXCEEDED
        ) {
            get(Source.CACHE).await()
        } else {
            throw e
        }
    }
}
