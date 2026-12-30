package com.media.manager621

import android.app.AlertDialog
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.provider.DocumentsContract
import android.graphics.BitmapFactory
import android.media.MediaPlayer
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.fragment.app.FragmentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.documentfile.provider.DocumentFile
import java.util.concurrent.Executor

/**
 * Native-first Android file manager alpha. SAF grants are persisted by the OS.
 * Protected Android folders are deliberately not bypassed.
 */
class MainActivity : FragmentActivity() {
    internal var shortcuts=emptyMap<String,()->Unit>()
    override fun onKeyDown(keyCode:Int,event:android.view.KeyEvent):Boolean {
        val modifier=when {event.isCtrlPressed->"ctrl+";event.isAltPressed->"alt+";else->""}
        if(unlocked && modifier.isNotEmpty() && event.repeatCount==0)shortcuts[modifier+event.displayLabel.lowercaseChar()]?.let {it();return true}
        return super.onKeyDown(keyCode,event)
    }
    internal var closeTerminal: (() -> Unit)? = null
    @Volatile internal var rootSession = false
        set(value){field=value;if(!value)extendedRoot=false}
    internal var extendedRoot=false
    internal lateinit var vault: Vault
    internal lateinit var pin: PinSecurity
    internal lateinit var rootLayout: LinearLayout
    internal lateinit var content: LinearLayout
    internal var currentFolder: DocumentFile? = null
    internal var selected: DocumentFile? = null
    @Volatile internal var unlocked = false
    internal var backgroundAt = 0L
    internal var audio: MediaPlayer? = null
    internal var awaitingAllFilesPermission = false
    internal var awaitingMediaSettings: MediaKind? = null
    internal var storageRefresh: (() -> Unit)? = null
    private var lastAccess = false
    private val storageReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: android.content.Context, intent: Intent) {
            if (unlocked && !isFinishing && !isDestroyed) storageRefresh?.invoke()
        }
    }
    internal var showHidden = true
    internal var sortBySize = false
    internal var query = ""
    internal var clipboard: java.io.File? = null
    internal var transfer:Pair<List<java.io.File>,Boolean>?=null
    internal var cutClipboard = false
    internal var previewBack: (() -> Unit)? = null
    private var pendingExternalView = true
    internal val listingExecutor = java.util.concurrent.Executors.newSingleThreadExecutor()
    @Volatile internal var listingGeneration = 0
    internal val mediaThumbs by lazy { MediaThumbs(this) }
    internal var mediaRequestedBefore = false
    internal var requestedMediaKind = MediaKind.PHOTOS
    internal val mediaPermissionRequest = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { _ ->
        if (!unlocked) { unlock(); return@registerForActivityResult }
        if (mediaPermissionGranted(requestedMediaKind)) showMediaFolders(requestedMediaKind)
        else showMediaPermissionDialog(requestedMediaKind)
    }

    internal val credentialReset = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == RESULT_OK) { pin.resetAttempts(); unlock() }
    }

    internal var archiveDestination:((DocumentFile)->Unit)?=null
    internal val archivePicker=registerForActivityResult(ActivityResultContracts.OpenDocumentTree()){uri->
        val deliver=archiveDestination
        archiveDestination=null
        if(unlocked && uri!=null && deliver!=null)DocumentFile.fromTreeUri(this,uri)?.let(deliver)
    }
    internal val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                val read = Intent.FLAG_GRANT_READ_URI_PERMISSION
                try {
                    contentResolver.takePersistableUriPermission(uri, read or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                } catch (_: SecurityException) {
                    contentResolver.takePersistableUriPermission(uri, read)
                }
                getSharedPreferences("mm621-folders", MODE_PRIVATE).edit()
                    .putString("last", uri.toString()).apply()
                currentFolder = DocumentFile.fromTreeUri(this, uri)
                android.util.Log.d("MM621", "SAF folder permission granted")
                render()
            } catch (e: Exception) { android.util.Log.e("MM621", "SAF permission failed", e); error("Folder access denied: ${e.message}") }
        }
    }
    internal var pendingSafTransfer: Pair<DocumentFile, Boolean>? = null
    internal val transferPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pending = pendingSafTransfer
        pendingSafTransfer = null
        if (uri != null && pending != null && unlocked) {
            try {
                contentResolver.takePersistableUriPermission(
                    uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                val destination = DocumentFile.fromTreeUri(this, uri)
                if (destination == null || !destination.isDirectory) {
                    error("Destination is not a writable folder.")
                } else {
                    transferSafFile(pending.first, destination, pending.second)
                }
            } catch (e: Exception) {
                android.util.Log.e("MM621", "SAF transfer destination rejected", e)
                error("Cannot access destination folder: ${e.message}")
            }
        }
    }

    internal var exportEntry:String?=null
    internal val exportPicker=registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        val name=exportEntry;exportEntry=null
        if(uri!=null && name!=null && unlocked)portable(uri,name)
    }
    internal val importPicker=registerForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null && unlocked)portable(uri,null)
    }
    internal val vaultPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null && unlocked) {
            importAuthenticated(uri)

        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            vault = Vault(this)
            pin = PinSecurity(this)
            window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE,
                android.view.WindowManager.LayoutParams.FLAG_SECURE)
            android.util.Log.d("MM621", "Activity created; optional lock enabled: ${pin.lockEnabled}")
            if (pin.lockEnabled) unlock() else { unlocked = true; openHome() }
        } catch (failure: Exception) {
            android.util.Log.e("MM621", "Startup failed", failure)
            showStartupError(failure)
        }
    }
    private fun showStartupError(failure: Exception) {
        try {
            layout("Media Manager • recovery")
            note("Media Manager could not finish starting. Restart the app or reinstall the latest native APK. Your files have not been modified by this error.")
            button("Try again") { recreate() }
            AlertDialog.Builder(this).setTitle("Unable to open Media Manager")
                .setMessage(failure.localizedMessage ?: "An unexpected startup error occurred.")
                .setPositiveButton("Retry") { _, _ -> recreate() }
                .setNegativeButton("Close") { _, _ -> finish() }
                .show()
        } catch (secondary: Exception) {
            android.util.Log.e("MM621", "Recovery UI failed", secondary)
            Toast.makeText(applicationContext, "Media Manager could not start. Please reinstall the native APK.", Toast.LENGTH_LONG).show()
            finish()
        }
    }

    override fun onDestroy() {
        listingExecutor.shutdownNow()
        super.onDestroy()
    }

    override fun onStart() {
        super.onStart()
        val filter = android.content.IntentFilter().apply {
            addAction(Intent.ACTION_MEDIA_MOUNTED)
            addAction(Intent.ACTION_MEDIA_UNMOUNTED)
            addAction(Intent.ACTION_MEDIA_REMOVED)
            addAction(Intent.ACTION_MEDIA_BAD_REMOVAL)
            addDataScheme("file")
        }
        ContextCompat.registerReceiver(this, storageReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(this,storageReceiver,android.content.IntentFilter().apply {
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(android.hardware.usb.UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction("$packageName.USB_PERMISSION")
        },ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        closeTerminal?.invoke()
        closeTerminal=null
        unregisterReceiver(storageReceiver)
        super.onStop()
        backgroundAt = System.currentTimeMillis()
        audio?.release()
        audio = null
    }
    override fun onResume() {
        super.onResume()
        if (!::pin.isInitialized) return
        if (pin.lockEnabled && unlocked && backgroundAt > 0 &&
            System.currentTimeMillis() - backgroundAt > 30_000L) {
            awaitingMediaSettings = null
            unlocked = false
            unlock()
            return
        }
        if (!unlocked) return
        val wasAway = backgroundAt > 0
        backgroundAt = 0L
        val gainedAccess = !lastAccess && hasAllFilesAccess()
        val revoked=lastAccess && !hasAllFilesAccess()
        lastAccess = hasAllFilesAccess()
        if(revoked){transfer=null;clipboard=null;showVolumes();return}
        val media = awaitingMediaSettings
        awaitingMediaSettings = null
        if (media != null && mediaPermissionGranted(media)) {
            showMediaFolders(media)
            return
        }
        if (awaitingAllFilesPermission || (wasAway && gainedAccess && storageRefresh != null)) {
            awaitingAllFilesPermission = false
            if (unlocked && hasAllFilesAccess()) {
                browseInternal(Environment.getExternalStorageDirectory())
                return
            }
            toast("Storage access not granted. You can still select individual folders.")
        }
        if (wasAway) storageRefresh?.invoke()
    }

    internal fun layout(title: String, compact: Boolean = false) {
        shortcuts=emptyMap()
        closeTerminal?.invoke()
        closeTerminal=null
        storageRefresh = null
        listingGeneration++
        rootLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xff101014.toInt())
            setPadding(18, 24, 18, 16)
        }
        val header = TextView(this).apply {
            text = title
            textSize = 23f
            setTextColor(0xffd8b46b.toInt())
            setPadding(0, 0, 0, 12)
        }
        val brandIcon = ImageView(this).apply {
            setImageResource(R.drawable.media_manager_user_icon)
            scaleType = ImageView.ScaleType.FIT_CENTER
            contentDescription = "Media-Manager TN-621 logo"
        }
        if (!compact) rootLayout.addView(brandIcon, LinearLayout.LayoutParams(-1, (100 * resources.displayMetrics.density).toInt()))
        rootLayout.addView(header)
        if (rootSession) rootLayout.addView(TextView(this).apply { text = "Root mode active · read-only system files · tap to end"; setTextColor(0xffffb080.toInt()); setOnClickListener { rootSession=false; showSecuritySettings() } })
        val scroll = ScrollView(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)
        rootLayout.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(rootLayout)
    }
    internal fun button(label: String, action: () -> Unit) {
        val b = Button(this).apply {
            text = label
            isAllCaps = false
            setOnClickListener { action() }
        }
        content.addView(b, LinearLayout.LayoutParams(-1, -2))
    }
    internal fun note(text: String) {
        content.addView(TextView(this).apply {
            this.text = text
            textSize = 14f
            setTextColor(0xffded9cc.toInt())
            setPadding(4, 10, 4, 10)
        })
    }
    internal fun toast(text: String) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
    internal fun error(text: String) = AlertDialog.Builder(this).setTitle("Media Manager")
        .setMessage(text).setPositiveButton("OK", null).show()

    internal fun openHome() {
        if (!unlocked) { unlock(); return }
        if (pendingExternalView && intent?.action == Intent.ACTION_VIEW) {
            pendingExternalView = false
            val uri = intent?.data
            if (uri?.scheme == "content" && (intent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)) {
                val mime = contentResolver.getType(uri) ?: intent.type ?: "application/octet-stream"
                val name = DocumentFile.fromSingleUri(this, uri)?.name ?: "Shared document"
                previewBack = { render() }
                openFile(uri, name, mime, -1L)
                return
            }
            error("This link cannot be opened. Select a document from a trusted provider.")
        }
        val launchExplorer = getSharedPreferences("mm621-settings", MODE_PRIVATE).getBoolean("open-explorer-on-launch", true)
        val openStorage = awaitingAllFilesPermission || launchExplorer
        awaitingAllFilesPermission = false
        if (openStorage && hasAllFilesAccess()) browseInternal(Environment.getExternalStorageDirectory()) else showMediaHome()
    }


}
