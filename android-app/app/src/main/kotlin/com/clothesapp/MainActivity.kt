package com.clothesapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.clothesapp.ui.components.ClothesAppTheme
import com.clothesapp.ui.navigation.ClothesNavigation
import com.clothesapp.ui.home.HomeViewModel
import com.clothesapp.ui.home.DemoOutfitActions
import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val homeModel = ViewModelProvider(this, HomeViewModel.factory(DemoOutfitActions()))[HomeViewModel::class.java]
        setContent {
            ClothesAppTheme {
                ClothesNavigation(homeModel)
            }
        }
    }
}
