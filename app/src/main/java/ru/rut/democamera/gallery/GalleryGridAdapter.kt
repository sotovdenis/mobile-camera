package ru.rut.democamera.gallery

import android.content.Intent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import ru.rut.democamera.media.MediaViewerActivity
import ru.rut.democamera.databinding.ItemGalleryGridBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class GalleryGridAdapter(private val fileArray: Array<File>) :
    RecyclerView.Adapter<GalleryGridAdapter.ViewHolder>() {

    class ViewHolder(private val binding: ItemGalleryGridBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(file: File) {
            Glide.with(binding.root)
                .load(file)
                .centerCrop()
                .into(binding.gridImage)

            val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            binding.dateText.text = dateFormat.format(Date(file.lastModified()))

            if (file.extension == "mp4") {
                binding.videoIndicator.visibility = View.VISIBLE
            } else {
                binding.videoIndicator.visibility = View.GONE
            }

            binding.root.setOnClickListener {
                val intent = Intent(binding.root.context, MediaViewerActivity::class.java)
                intent.putExtra("file_path", file.absolutePath)
                binding.root.context.startActivity(intent)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val layoutInflater = LayoutInflater.from(parent.context)
        return ViewHolder(ItemGalleryGridBinding.inflate(layoutInflater, parent, false))
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(fileArray[position])
    }

    override fun getItemCount(): Int = fileArray.size
}
