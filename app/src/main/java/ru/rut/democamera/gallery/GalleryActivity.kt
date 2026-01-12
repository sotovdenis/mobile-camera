package ru.rut.democamera.gallery

import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import ru.rut.democamera.databinding.ActivityGalleryBinding
import java.io.File

class GalleryActivity : AppCompatActivity() {
    private lateinit var binding: ActivityGalleryBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()

        binding = ActivityGalleryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        loadGallery()
    }

    override fun onResume() {
        super.onResume()
        loadGallery()
    }

    private fun loadGallery() {
        val directory = File(externalMediaDirs[0].absolutePath)
        val files = directory.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

        val adapter = GalleryGridAdapter(files.toTypedArray())
        binding.galleryRecycler.adapter = adapter
    }
}
