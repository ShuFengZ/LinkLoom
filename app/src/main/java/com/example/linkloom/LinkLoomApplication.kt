package com.example.linkloom

import android.app.Application
import com.example.linkloom.data.ItemRepository
import com.example.linkloom.data.local.LinkLoomDatabase

class LinkLoomApplication : Application() {

    val database by lazy { LinkLoomDatabase.get(this) }

    val repository by lazy { ItemRepository(database) }
}
