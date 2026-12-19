package com.app.pychromedroid.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.rememberScrollState
import androidx.compose.foundation.gestures.snapping.ScrollableColumn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.spacer
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ConsolePanel(logs: kotlinx.coroutines.flow.StateFlow<List<String>>, modifier: Modifier = Modifier) {
    val scrollState = remember { rememberScrollState(0) }
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117)),
        verticalArrangement = Arrangement.Bottom
    ) {
        ScrollableColumn(state = scrollState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                logs.value.forEach { line ->
                    Text(
                        text = line,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                        overflow = TextOverflow.Ellipsis
                    )
                }
                spacer(size = androidx.compose.ui.unit.DpSize(0.dp, 8.dp))
            }
        }
    }
}

@Composable
fun SimpleCodeEditor(
    code: String,
    onCodeChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val text = remember { mutableStateOf(code) }
    TextField(
        value = text.value,
        onValueChange = { newText ->
            text.value = newText
            onCodeChange(newText)
        },
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1117))
            .padding(12.dp),
        singleLine = false,
        keyboardOptions = KeyboardOptions.Default.copy(imeAction = androidx.compose.ui.text.input.ImeAction.None),
        textStyle = androidx.compose.ui.text.TextStyle(
            fontFamily = FontFamily.Monospace,
            fontSize = 13.sp,
            color = Color.White,
            fontWeight = FontWeight.Normal
        ),
        colors = androidx.compose.material3.TextFieldDefaults.textFieldColors(
            backgroundColor = Color(0xFF0D1117),
            unfocusedContainerColor = Color(0xFF0D1117),
            focusedContainerColor = Color(0xFF0D1117),
            cursorColor = Color.White,
            textColor = Color.White,
            placeholderColor = Color.Gray
        )
    )
}
