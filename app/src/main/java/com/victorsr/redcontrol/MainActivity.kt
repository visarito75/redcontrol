package com.victorsr.redcontrol

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_WEAK
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.victorsr.redcontrol.ui.MainViewModel
import com.victorsr.redcontrol.ui.nav.RedControlNavGraph
import com.victorsr.redcontrol.ui.theme.RedControlTheme
import com.victorsr.redcontrol.work.CountdownService

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by lazy {
        val repo = (application as RedControlApp).repository
        androidx.lifecycle.ViewModelProvider(this, MainViewModel.Factory(repo))[MainViewModel::class.java]
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RedControlTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var unlocked by remember { mutableStateOf(!needsAuth()) }

                    if (unlocked) {
                        if (viewModel.isLinked()) CountdownService.start(this)
                        RedControlNavGraph(
                            viewModel = viewModel,
                            license = (application as RedControlApp).licenseManager,
                        )
                    } else {
                        LockScreen(onUnlock = { authenticate { unlocked = true } })
                    }
                }
            }
        }
        if (needsAuth()) authenticate { recreate() }
    }

    private fun needsAuth(): Boolean {
        if (!(application as RedControlApp).repository.isLinked()) return false
        val can = BiometricManager.from(this)
            .canAuthenticate(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
        return can == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun authenticate(onSuccess: () -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }
            })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("RedControl")
            .setSubtitle("Desbloquea para administrar tu red")
            .setAllowedAuthenticators(BIOMETRIC_WEAK or DEVICE_CREDENTIAL)
            .build()
        prompt.authenticate(info)
    }
}

@androidx.compose.runtime.Composable
private fun LockScreen(onUnlock: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("App bloqueada", style = MaterialTheme.typography.headlineSmall)
        Button(onClick = onUnlock, modifier = Modifier.padding(top = 16.dp)) { Text("Desbloquear") }
    }
}
