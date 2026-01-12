package ru.rut.democamera.media

import android.R
import android.os.Bundle
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import ru.rut.democamera.databinding.ActivityMediaViewerBinding
import java.io.File

class MediaViewerActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMediaViewerBinding
    private lateinit var files: List<File>
    private var currentPosition = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()

        binding = ActivityMediaViewerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val filePath = intent.getStringExtra("file_path") ?: return
        val currentFile = File(filePath)

        val directory = File(externalMediaDirs[0].absolutePath)
        files = directory.listFiles()?.sortedByDescending { it.lastModified() } ?: emptyList()

        currentPosition = files.indexOf(currentFile)
        if (currentPosition == -1) currentPosition = 0

        val adapter = MediaPagerAdapter(files)
        binding.mediaPager.adapter = adapter
        binding.mediaPager.setCurrentItem(currentPosition, false)

        binding.mediaPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                super.onPageSelected(position)
                currentPosition = position
            }
        })

        binding.backBtn.setOnClickListener {
            finish()
        }

        binding.deleteBtn.setOnClickListener {
            showDeleteDialog()
        }
    }

    private fun showDeleteDialog() {
        AlertDialog.Builder(this)
            .setTitle("Удалить файл?")
            .setMessage("Вы уверены, что хотите удалить этот файл?")
            .setPositiveButton("Удалить") { _, _ ->
                if (currentPosition < files.size && files[currentPosition].delete()) {
                    finish()
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        val recyclerView = binding.mediaPager.getChildAt(0) as? RecyclerView
        recyclerView?.let {
            for (i in 0 until it.childCount) {
                val holder =
                    it.getChildViewHolder(it.getChildAt(i)) as? MediaPagerAdapter.MediaPageViewHolder
                holder?.stopVideo()
            }
        }
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out)
    }
}
