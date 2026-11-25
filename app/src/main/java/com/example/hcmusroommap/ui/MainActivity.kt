package com.example.hcmusroommap.ui

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import com.example.hcmusroommap.data.CampusJsonParser
import com.example.hcmusroommap.databinding.ActivityMainBinding

/** Hosts the D1 placeholder screen and verifies that the campus asset loads. */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val json = assets.open("campus.json").bufferedReader().use { it.readText() }
        val campus = CampusJsonParser().parse(json)
        Log.d("HcmusRoomMap", "Loaded ${campus.allRooms.size} rooms")
    }
}
