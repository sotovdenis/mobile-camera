package ru.rut.democamera

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.appcompat.app.AppCompatActivity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.RequiresApi
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.*
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.android.material.snackbar.Snackbar
import com.google.common.util.concurrent.ListenableFuture
import ru.rut.democamera.databinding.ActivityMainBinding
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var binding: ActivityMainBinding
    private lateinit var cameraProviderFuture: ListenableFuture<ProcessCameraProvider>
    private lateinit var cameraSelector: CameraSelector
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var recording: Recording? = null
    private lateinit var cameraExecutor: ExecutorService
    private var camera: Camera? = null
    private var isPhotoMode = true
    private var isGridVisible = false
    private var isRecording = false

    private var recordingStartTime = 0L
    private val timerHandler = Handler(Looper.getMainLooper())
    private val timerRunnable = object : Runnable {
        override fun run() {
            val elapsedMillis = System.currentTimeMillis() - recordingStartTime
            val seconds = (elapsedMillis / 1000) % 60
            val minutes = (elapsedMillis / 1000) / 60
            binding.timerText.text = String.format("%02d:%02d", minutes, seconds)
            timerHandler.postDelayed(this, 1000)
        }
    }

    private val focusIndicatorHandler = Handler(Looper.getMainLooper())

    private val cameraPermissionResult = // ml7
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (isGranted) {
                startCamera()
            } else {
                Snackbar.make(binding.root, "The camera permission is necessary", Snackbar.LENGTH_INDEFINITE).show()
            }
        }

    private val audioPermissionResult = // ml7
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
            if (!isGranted) {
                Toast.makeText(this, "Audio permission needed for video", Toast.LENGTH_SHORT).show()
            }
        }

    private fun startCamera() { // ml7
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(binding.preview.surfaceProvider)
        }

        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()

            if (isPhotoMode) {
                imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
                    .build()
            } else {
                val recorder = Recorder.Builder()
                    .setQualitySelector(QualitySelector.from(Quality.HIGHEST))
                    .build()
                videoCapture = VideoCapture.withOutput(recorder)
            }

            try {
                cameraProvider.unbindAll()
                camera = if (isPhotoMode) {
                    cameraProvider.bindToLifecycle(this, cameraSelector, preview, imageCapture)
                } else {
                    cameraProvider.bindToLifecycle(this, cameraSelector, preview, videoCapture)
                }

                setupZoomControls()
                setupTapToFocus()
                setupPinchToZoom()

            } catch (exc: Exception) {
                Log.e("TAG", "Use case binding failed", exc)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun setupZoomControls() { // ml7
        camera?.cameraInfo?.zoomState?.observe(this) { zoomState ->
            val maxZoom = zoomState.maxZoomRatio
            val minZoom = zoomState.minZoomRatio

            if (maxZoom <= minZoom || maxZoom <= 1.1f) {
                binding.zoomContainer.visibility = View.GONE
                Log.w("TAG", "Zoom not supported: min=$minZoom, max=$maxZoom")
                return@observe
            }

            binding.zoomContainer.visibility = View.VISIBLE
            binding.zoomTextMax.text = String.format("%.0fx", maxZoom)

            binding.zoomSlider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    val zoomRatio = minZoom + (progress / 100f) * (maxZoom - minZoom)
                    camera?.cameraControl?.setZoomRatio(zoomRatio)

                    if (zoomRatio >= 1f && zoomRatio < 1.5f) {
                        binding.zoomText1x.setTextColor(resources.getColor(R.color.iphone_yellow, null))
                    } else {
                        binding.zoomText1x.setTextColor(resources.getColor(R.color.white, null))
                    }
                }

                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTapToFocus() { // ml7
        binding.preview.setOnTouchListener { view, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    val meteringPoint = binding.preview.meteringPointFactory.createPoint(event.x, event.y)
                    val action = FocusMeteringAction.Builder(meteringPoint).build()
                    camera?.cameraControl?.startFocusAndMetering(action)

                    showFocusIndicator(event.x, event.y)

                    return@setOnTouchListener true
                }
            }
            false
        }
    }

    private fun showFocusIndicator(x: Float, y: Float) { // ml7
        binding.focusIndicator.x = x - binding.focusIndicator.width / 2
        binding.focusIndicator.y = y - binding.focusIndicator.height / 2
        binding.focusIndicator.visibility = View.VISIBLE

        focusIndicatorHandler.removeCallbacksAndMessages(null)
        focusIndicatorHandler.postDelayed({
            binding.focusIndicator.visibility = View.GONE
        }, 1500)
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupPinchToZoom() { // ml7
        val scaleGestureDetector = ScaleGestureDetector(this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    camera?.cameraInfo?.zoomState?.value?.let { zoomState ->
                        val currentZoomRatio = zoomState.zoomRatio
                        val maxZoom = zoomState.maxZoomRatio
                        val minZoom = zoomState.minZoomRatio
                        val delta = detector.scaleFactor
                        val newZoom = (currentZoomRatio * delta).coerceIn(minZoom, maxZoom)
                        camera?.cameraControl?.setZoomRatio(newZoom)

                        val progress = ((newZoom - minZoom) / (maxZoom - minZoom) * 100).toInt()
                        binding.zoomSlider.progress = progress
                    }
                    return true
                }
            })

        var lastTouchX = 0f
        var lastTouchY = 0f

        binding.preview.setOnTouchListener { view, event ->
            scaleGestureDetector.onTouchEvent(event)

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    lastTouchX = event.x
                    lastTouchY = event.y
                }
                MotionEvent.ACTION_UP -> {
                    val deltaX = Math.abs(event.x - lastTouchX)
                    val deltaY = Math.abs(event.y - lastTouchY)

                    if (deltaX < 10 && deltaY < 10 && !scaleGestureDetector.isInProgress) {
                        val meteringPoint = binding.preview.meteringPointFactory.createPoint(event.x, event.y)
                        val action = FocusMeteringAction.Builder(meteringPoint).build()
                        camera?.cameraControl?.startFocusAndMetering(action)

                        showFocusIndicator(event.x, event.y)
                    }
                }
            }
            true
        }
    }

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onCreate(savedInstanceState: Bundle?) { // ml7
        super.onCreate(savedInstanceState)

        supportActionBar?.hide()

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraSelector = CameraSelector.DEFAULT_BACK_CAMERA

        cameraExecutor = Executors.newSingleThreadExecutor()

        cameraPermissionResult.launch(android.Manifest.permission.CAMERA)
        audioPermissionResult.launch(android.Manifest.permission.RECORD_AUDIO)

        binding.gridToggleBtn.setOnClickListener {
            toggleGrid()
        }

        binding.modeToggleGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                when (checkedId) {
                    R.id.photo_mode_btn -> {
                        if (!isPhotoMode) {
                            isPhotoMode = true
                            binding.imgCaptureBtn.setImageResource(R.drawable.outline_camera_24)
                            startCamera()
                        }
                    }
                    R.id.video_mode_btn -> {
                        if (isPhotoMode) {
                            isPhotoMode = false
                            binding.imgCaptureBtn.setImageResource(R.drawable.outline_camera_video_24)
                            startCamera()
                        }
                    }
                }
            }
        }

        binding.imgCaptureBtn.setOnClickListener {
            if (isPhotoMode) {
                takePhoto()
                animateFlash()
            } else {
                if (!isRecording) {
                    startVideoRecording()
                } else {
                    stopVideoRecording()
                }
            }
        }

        binding.switchBtn.setOnClickListener {
            switchCamera()
        }

        binding.galleryBtn.setOnClickListener {
            val intent = Intent(this, GalleryActivity::class.java)
            startActivity(intent)
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        }
    }

    private fun toggleGrid() {
        isGridVisible = !isGridVisible
        binding.cameraGrid.visibility = if (isGridVisible) View.VISIBLE else View.GONE
    }

    private fun switchCamera() { // ml7
        if (isRecording) {
            stopVideoRecording()
            Handler(Looper.getMainLooper()).postDelayed({
                cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                startCamera()
                Handler(Looper.getMainLooper()).postDelayed({
                    startVideoRecording()
                }, 500)
            }, 300)
        } else {
            cameraSelector = if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            startCamera()
        }
    }

    override fun onDestroy() { // ml7
        super.onDestroy()
        cameraExecutor.shutdown()
        timerHandler.removeCallbacks(timerRunnable)
        focusIndicatorHandler.removeCallbacksAndMessages(null)
    }

    private fun takePhoto() { // ml7
        val imageCapture = imageCapture ?: return

        val fileName = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
            .format(System.currentTimeMillis()) + ".jpg"
        val file = File(externalMediaDirs[0], fileName)

        val outputOptions = ImageCapture.OutputFileOptions.Builder(file).build()

        imageCapture.takePicture(
            outputOptions,
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageSavedCallback {
                override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                    Log.i("TAG", "The image has been saved in ${file.toUri()}")
                }

                override fun onError(exc: ImageCaptureException) {
                    Toast.makeText(this@MainActivity, "Error taking photo", Toast.LENGTH_LONG).show()
                    Log.e("TAG", "Error taking photo", exc)
                }
            })
    }

    @SuppressLint("MissingPermission")
    private fun startVideoRecording() { // ml7
        val videoCapture = videoCapture ?: return

        val fileName = SimpleDateFormat("yyyy-MM-dd-HH-mm-ss-SSS", Locale.US)
            .format(System.currentTimeMillis()) + ".mp4"
        val file = File(externalMediaDirs[0], fileName)

        val outputOptions = FileOutputOptions.Builder(file).build()

        recording = videoCapture.output
            .prepareRecording(this, outputOptions)
            .withAudioEnabled()
            .start(ContextCompat.getMainExecutor(this)) { recordEvent ->
                when (recordEvent) {
                    is VideoRecordEvent.Start -> {
                        isRecording = true
                        binding.imgCaptureBtn.setImageResource(R.drawable.ic_stop)
                        binding.timerText.visibility = View.VISIBLE
                        recordingStartTime = System.currentTimeMillis()
                        timerHandler.post(timerRunnable)
                    }
                    is VideoRecordEvent.Finalize -> {
                        isRecording = false
                        if (!recordEvent.hasError()) {
                            Log.i("TAG", "Video saved to ${file.toUri()}")
                        } else {
                            Log.e("TAG", "Video recording error: ${recordEvent.error}")
                        }
                    }
                }
            }
    }

    private fun stopVideoRecording() { // ml7
        recording?.stop()
        recording = null
        isRecording = false
        binding.imgCaptureBtn.setImageResource(R.drawable.outline_camera_video_24)
        binding.timerText.visibility = View.GONE
        timerHandler.removeCallbacks(timerRunnable)
    }

    @RequiresApi(Build.VERSION_CODES.M)
    private fun animateFlash() {
        binding.root.postDelayed({
            binding.root.foreground = ColorDrawable(Color.WHITE)
            binding.root.postDelayed({
                binding.root.foreground = null
            }, 50)
        }, 100)
    }

    override fun finish() {
        super.finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }
}
