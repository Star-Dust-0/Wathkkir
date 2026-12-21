package com.example.fajr.data
// Secondary reconstruction from historical CityItem Java and APK bk.
data class CityItem(
    val cityNameAr: String,
    val cityNameEn: String,
    val countryNameAr: String,
    val countryNameEn: String,
    val latitude: Double,
    val longitude: Double,
    val id: Int = 0
)
