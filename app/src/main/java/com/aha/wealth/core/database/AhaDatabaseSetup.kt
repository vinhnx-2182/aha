package com.aha.wealth.core.database

import androidx.room3.RoomDatabase

fun RoomDatabase.Builder<AhaDatabase>.withAhaSetup(): RoomDatabase.Builder<AhaDatabase> =
    addMigrations(
        Migration1To2,
        Migration2To3,
        Migration3To4,
        Migration4To5,
        Migration5To6,
        Migration6To7,
        Migration7To8,
        Migration8To9,
    ).addCallback(DefaultCategorySeed)
