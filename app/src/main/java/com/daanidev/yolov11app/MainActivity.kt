package com.daanidev.yolov11app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.daanidev.yolov11app.ui.ModelSelectionScreen
import com.daanidev.yolov11app.ui.auth.LoginScreen
import com.daanidev.yolov11app.ui.auth.SignupScreen
import com.daanidev.yolov11app.ui.camera.CameraDetectionScreen
import com.daanidev.yolov11app.ui.theme.Yolov11AppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            Yolov11AppTheme {
                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    MyApp(modifier = Modifier.padding(innerPadding))
                }
            }
        }
    }
}

@Composable
fun MyApp(modifier: Modifier) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        modifier = modifier,
        startDestination = "model_selection"
    ) {

        /* ---------------- MODEL SELECTION ---------------- */
        composable("model_selection") {
            ModelSelectionScreen(
                onHelmetModelClick = {
                    navController.navigate("modelScreen/true/false")
                },
                onLicensePlateModelClick = {
                    navController.navigate("modelScreen/false/true")
                },
                onPretrainedModelClick = {
                    navController.navigate("modelScreen/false/false")
                },
                onLoginClick = {
                    navController.navigate("login")
                },
                onSignupClick = {
                    navController.navigate("signup")
                }
            )
        }

        /* ---------------- CAMERA SCREEN ---------------- */
        composable("modelScreen/{isHelmet}/{isLicensePlate}") { backStackEntry ->
            val isHelmet =
                backStackEntry.arguments?.getString("isHelmet")?.toBoolean() == true
            val isLicensePlate =
                backStackEntry.arguments?.getString("isLicensePlate")?.toBoolean() == true

            CameraDetectionScreen(
                isHelmet = isHelmet,
                isLicensePlate = isLicensePlate,
                onBack = {
                    navController.popBackStack()
                }
            )
        }

        /* ---------------- LOGIN ---------------- */
        composable("login") {
            LoginScreen(
                onLoginSuccess = {
                    navController.popBackStack()
                },
                onSignupClick = {
                    navController.navigate("signup")
                }
            )
        }

        /* ---------------- SIGNUP ---------------- */
        composable("signup") {
            SignupScreen(
                onSignupSuccess = {
                    navController.popBackStack()
                },
                onLoginClick = {
                    navController.navigate("login")
                }
            )
        }
    }
}
