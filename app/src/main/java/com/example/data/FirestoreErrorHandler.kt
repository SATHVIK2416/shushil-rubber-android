package com.example.data

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

object FirestoreErrorHandler {

    fun handleFirestoreError(
        exception: Throwable,
        operationType: OperationType,
        path: String?
    ): String {
        // Paths, exception messages and account metadata may contain personal data.
        val reason = (exception as? FirebaseFirestoreException)?.code?.name
            ?: exception.javaClass.simpleName
        val collection = path?.split('/')?.getOrNull(2)?.takeIf {
            it in setOf("plastics", "components", "production_entries", "suppliers", "supplier_orders")
        } ?: "database"
        Log.e("FirestoreError", "${operationType.value} $collection ($reason)")
        return when {
            exception is FirebaseFirestoreException &&
                exception.code == FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Access denied while syncing data. Please verify your Google account."
            exception is FirebaseFirestoreException &&
                exception.code == FirebaseFirestoreException.Code.UNAVAILABLE ->
                "Cloud database temporarily unreachable. Check your connection and retry."
            else -> exception.localizedMessage ?: "Cloud sync error"
        }
    }
}
