package com.daanidev.yolov11app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.SportsMotorsports
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.draw.shadow

@Composable
fun ModelSelectionScreen(
    onHelmetModelClick: () -> Unit,
    onLicensePlateModelClick: () -> Unit,
    onPretrainedModelClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0F1A))
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Title
        Text(
            text = "Select Model Type",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF00E5FF),
            modifier = Modifier.padding(bottom = 48.dp)
        )

        // Helmet Model
        IconButtonWithText(
            icon = Icons.Filled.SportsMotorsports,
            text = "Helmet Model",
            containerColor = Color(0xFF2979FF),
            contentColor = Color.White,
            onClick = onHelmetModelClick
        )

        Spacer(modifier = Modifier.height(20.dp))

        // License Plate Model
        IconButtonWithText(
            icon = Icons.Filled.DirectionsCar,
            text = "License Plate Model",
            containerColor = Color(0xFFFFC107),
            contentColor = Color.Black,
            onClick = onLicensePlateModelClick
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Pretrained Model
        IconButtonWithText(
            icon = Icons.Filled.Check,
            text = "Pretrained Model",
            containerColor = Color(0xFFFF5252),
            contentColor = Color.White,
            onClick = onPretrainedModelClick
        )
    }
}

@Composable
fun IconButtonWithText(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .shadow(6.dp, RoundedCornerShape(16.dp)), // subtle shadow for professional look
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
        shape = RoundedCornerShape(16.dp),
        elevation = ButtonDefaults.buttonElevation(
            defaultElevation = 6.dp,
            pressedElevation = 2.dp
        )

    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start,
            modifier = Modifier.padding(start = 16.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = text,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.width(16.dp))
            Text(
                text = text,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
