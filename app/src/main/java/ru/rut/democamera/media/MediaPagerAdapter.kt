package ru.rut.democamera.media

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.MediaController
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import ru.rut.democamera.databinding.ItemMediaPageBinding
import java.io.File

class MediaPagerAdapter(private val files: List<File>) :
    RecyclerView.Adapter<MediaPagerAdapter.MediaPageViewHolder>() {

    class MediaPageViewHolder(private val binding: ItemMediaPageBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(file: File) { 
            if (file.extension == "mp4") {
                binding.videoView.visibility = View.VISIBLE
                binding.fullImage.visibility = View.GONE

                val mediaController = MediaController(binding.root.context)
                mediaController.setAnchorView(binding.videoView)
                binding.videoView.setMediaController(mediaController)
                binding.videoView.setVideoURI(Uri.fromFile(file))
                binding.videoView.start()
            } else {
                binding.fullImage.visibility = View.VISIBLE
                binding.videoView.visibility = View.GONE
                Glide.with(binding.root.context).load(file).into(binding.fullImage)
            }
        }

        fun stopVideo() { 
            if (binding.videoView.isPlaying) {
                binding.videoView.stopPlayback()
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaPageViewHolder { 
        val layoutInflater = LayoutInflater.from(parent.context)
        return MediaPageViewHolder(ItemMediaPageBinding.inflate(layoutInflater, parent, false))
    }

    override fun onBindViewHolder(holder: MediaPageViewHolder, position: Int) { 
        holder.bind(files[position])
    }

    override fun getItemCount(): Int = files.size

    override fun onViewRecycled(holder: MediaPageViewHolder) { 
        super.onViewRecycled(holder)
        holder.stopVideo()
    }
}
