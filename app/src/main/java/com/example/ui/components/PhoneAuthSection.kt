package com.example.ui.components

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.IgBlue
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import java.util.concurrent.TimeUnit

object PhoneAuthValidation {
    private val E164_REGEX = Regex("^\\+[1-9][0-9]{7,14}$")

    /**
     * Normalizes Indian local numbers (10 digits) with default `+91`,
     * or accepts any full E.164 international number starting with `+`.
     */
    fun normalizeToE164(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[\\s\\-()]"), "")
        return when {
            cleaned.startsWith("+") -> cleaned
            cleaned.length == 10 && cleaned.all { it.isDigit() } -> "+91$cleaned"
            cleaned.length == 12 && cleaned.startsWith("91") && cleaned.all { it.isDigit() } -> "+$cleaned"
            else -> cleaned
        }
    }

    fun validatePhoneNumber(raw: String): String? {
        val normalized = normalizeToE164(raw)
        return when {
            normalized.isBlank() -> "Enter your mobile number"
            !E164_REGEX.matches(normalized) ->
                "Enter a valid 10-digit Indian number or full E.164 number (e.g. +919876543210)"
            else -> null
        }
    }

    fun validateOtp(raw: String): String? {
        val cleaned = raw.trim()
        return when {
            cleaned.isBlank() -> "Enter the 6-digit OTP code"
            cleaned.length != 6 || !cleaned.all { it.isDigit() } -> "OTP must be exactly 6 digits"
            else -> null
        }
    }
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

/**
 * Real Firebase Phone Number OTP authentication UI.
 * Never simulates OTP delivery or accepts fake verification codes.
 */
@Composable
fun PhoneAuthSection(
    isConsentAccepted: Boolean,
    onConsentRequired: () -> Unit,
    onAuthSuccess: () -> Unit,
    onError: (String) -> Unit,
    isExternalLoading: Boolean = false,
    onBeforeStart: (() -> Boolean)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var phoneInput by remember { mutableStateOf("+91") }
    var otpInput by remember { mutableStateOf("") }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var otpError by remember { mutableStateOf<String?>(null) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifyingOtp by remember { mutableStateOf(false) }
    var resendCountdownSec by remember { mutableIntStateOf(0) }

    val auth = remember { runCatching { FirebaseAuth.getInstance() }.getOrNull() }

    LaunchedEffect(resendCountdownSec) {
        if (resendCountdownSec > 0) {
            delay(1_000L)
            resendCountdownSec -= 1
        }
    }

    fun signInWithPhoneCredential(credential: PhoneAuthCredential) {
        val firebaseAuth = auth
        if (firebaseAuth == null) {
            isVerifyingOtp = false
            onError("Firebase Auth is not configured for this build.")
            return
        }
        isVerifyingOtp = true
        firebaseAuth.signInWithCredential(credential)
            .addOnCompleteListener { task ->
                isVerifyingOtp = false
                if (task.isSuccessful) {
                    onAuthSuccess()
                } else {
                    val ex = task.exception
                    val msg = when (ex) {
                        is FirebaseAuthInvalidCredentialsException ->
                            "Invalid or expired OTP code. Please check the SMS and try again."
                        else -> ex?.message?.takeIf { it.isNotBlank() }
                            ?: "Phone verification failed. Please try again."
                    }
                    onError(msg)
                }
            }
    }

    fun startPhoneVerification(forceResend: Boolean) {
        if (!isConsentAccepted) {
            onConsentRequired()
            return
        }
        if (onBeforeStart != null && !onBeforeStart()) {
            return
        }
        val err = PhoneAuthValidation.validatePhoneNumber(phoneInput)
        phoneError = err
        if (err != null) return

        val firebaseAuth = auth
        val activity = context.findActivity()
        if (firebaseAuth == null || activity == null) {
            onError("Phone OTP requires Firebase Auth on an Android Activity.")
            return
        }

        val normalizedNumber = PhoneAuthValidation.normalizeToE164(phoneInput)
        isSendingOtp = true

        val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
            override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                isSendingOtp = false
                signInWithPhoneCredential(credential)
            }

            override fun onVerificationFailed(e: FirebaseException) {
                isSendingOtp = false
                val msg = when (e) {
                    is FirebaseAuthInvalidCredentialsException ->
                        "Invalid phone number format or Phone Auth is not enabled for this app."
                    is FirebaseTooManyRequestsException ->
                        "SMS quota exceeded or too many attempts. Please wait and try again later."
                    else -> e.message?.takeIf { it.isNotBlank() }
                        ?: "Could not send OTP. Verify Phone Auth, SHA-1/SHA-256, and google-services.json in Firebase Console."
                }
                onError(msg)
            }

            override fun onCodeSent(
                sentVerificationId: String,
                token: PhoneAuthProvider.ForceResendingToken
            ) {
                isSendingOtp = false
                verificationId = sentVerificationId
                resendToken = token
                resendCountdownSec = 60
            }
        }

        val optionsBuilder = PhoneAuthOptions.newBuilder(firebaseAuth)
            .setPhoneNumber(normalizedNumber)
            .setTimeout(60L, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(callbacks)

        if (forceResend && resendToken != null) {
            optionsBuilder.setForceResendingToken(resendToken!!)
        }

        runCatching {
            PhoneAuthProvider.verifyPhoneNumber(optionsBuilder.build())
        }.onFailure { e ->
            isSendingOtp = false
            onError(
                e.message?.takeIf { it.isNotBlank() }
                    ?: "Phone OTP could not start. Confirm Phone Authentication is enabled in Firebase Console."
            )
        }
    }

    val busy = isSendingOtp || isVerifyingOtp || isExternalLoading

    Column(modifier = modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = phoneInput,
            onValueChange = { next ->
                phoneInput = next
                if (phoneError != null) {
                    phoneError = PhoneAuthValidation.validatePhoneNumber(next)
                }
            },
            label = { Text(stringResource(R.string.phone_auth_number_label)) },
            placeholder = { Text("+919876543210") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Phone,
                    contentDescription = null
                )
            },
            enabled = !busy && verificationId == null,
            isError = phoneError != null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = IgBlue),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("phone_auth_number_input")
        )

        if (phoneError != null) {
            Text(
                text = phoneError.orEmpty(),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.testTag("phone_auth_number_error")
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (verificationId == null) {
            Button(
                onClick = { startPhoneVerification(forceResend = false) },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IgBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("phone_auth_send_otp_button")
            ) {
                if (isSendingOtp) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.phone_auth_sending_otp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Sms,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.phone_auth_send_otp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            OutlinedTextField(
                value = otpInput,
                onValueChange = { next ->
                    if (next.length <= 6 && next.all { it.isDigit() }) {
                        otpInput = next
                        if (otpError != null) {
                            otpError = PhoneAuthValidation.validateOtp(next)
                        }
                    }
                },
                label = { Text(stringResource(R.string.phone_auth_otp_label)) },
                placeholder = { Text("123456") },
                enabled = !busy,
                isError = otpError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = IgBlue),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_auth_otp_input")
            )

            if (otpError != null) {
                Text(
                    text = otpError.orEmpty(),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.testTag("phone_auth_otp_error")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    val err = PhoneAuthValidation.validateOtp(otpInput)
                    otpError = err
                    if (err == null) {
                        val cred = PhoneAuthProvider.getCredential(verificationId!!, otpInput.trim())
                        signInWithPhoneCredential(cred)
                    }
                },
                enabled = !busy,
                colors = ButtonDefaults.buttonColors(
                    containerColor = IgBlue,
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("phone_auth_verify_otp_button")
            ) {
                if (isVerifyingOtp) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.phone_auth_verifying))
                } else {
                    Text(
                        text = stringResource(R.string.phone_auth_verify_otp),
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                TextButton(
                    onClick = {
                        verificationId = null
                        otpInput = ""
                        otpError = null
                    },
                    enabled = !busy
                ) {
                    Text(
                        text = stringResource(R.string.phone_auth_change_number),
                        fontSize = 12.sp
                    )
                }

                TextButton(
                    onClick = { startPhoneVerification(forceResend = true) },
                    enabled = !busy && resendCountdownSec == 0,
                    modifier = Modifier.testTag("phone_auth_resend_button")
                ) {
                    Text(
                        text = if (resendCountdownSec > 0) {
                            stringResource(R.string.phone_auth_resend_countdown, resendCountdownSec)
                        } else {
                            stringResource(R.string.phone_auth_resend_otp)
                        },
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}
