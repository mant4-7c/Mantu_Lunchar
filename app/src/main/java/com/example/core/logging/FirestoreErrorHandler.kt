package com.example.core.logging

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

data class LocalDiagnosticLog(
    val id: String,
    val timestampFormatted: String,
    val severity: String,
    val category: String,
    val message: String,
    val details: String
)

object LauncherErrorLogger {
    private const val MAX_BUFFER = 80
    private val _logs = MutableStateFlow<List<LocalDiagnosticLog>>(emptyList())
    val logs: StateFlow<List<LocalDiagnosticLog>> = _logs.asStateFlow()

    fun record(severity: String, category: String, message: String, details: String = "") {
        val ts = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date())
        val entry = LocalDiagnosticLog(
            id = "${System.nanoTime()}",
            timestampFormatted = ts,
            severity = severity,
            category = category,
            message = message.take(120),
            details = details.take(400)
        )
        _logs.value = (listOf(entry) + _logs.value).take(MAX_BUFFER)
        when (severity) {
            "ERROR" -> Log.e("FormaLauncher/$category", "$message | $details")
            "WARN" -> Log.w("FormaLauncher/$category", "$message | $details")
            else -> Log.i("FormaLauncher/$category", "$message | $details")
        }
    }

    fun clear() {
        _logs.value = emptyList()
    }
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    LauncherErrorLogger.record(
        severity = "ERROR",
        category = "Firestore:${operationType.value}",
        message = rootError.message ?: "Firestore operation failed",
        details = "path=${path ?: "unknown"}"
    )
    return jsonString
}
