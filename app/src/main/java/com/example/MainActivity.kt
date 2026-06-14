package com.example

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModelProvider
import com.example.ui.AppClonerDashboard
import com.example.ui.AppClonerViewModel
import com.example.ui.theme.MyApplicationTheme

class MainActivity : FragmentActivity() {
    private lateinit var viewModel: AppClonerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Initialize the app view model
        viewModel = ViewModelProvider(this)[AppClonerViewModel::class.java]
        
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppClonerDashboard(
                        viewModel = viewModel,
                        activity = this
                    )
                }
            }
        }
    }
}

