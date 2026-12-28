package dubrowgn.wattz

import android.Manifest.permission
import android.app.Activity
import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

const val namespace = "dubrowgn.wattz"
const val batteryDataReq = "$namespace.battery-data-req"
const val batteryDataResp = "$namespace.battery-data-resp"
const val intervalMs = 1_250L
const val noteChannelId = "$namespace.status"
const val noteId = 1

class MainActivity : Activity() {
    private val batteryReceiver = BatteryDataReceiver()
    private lateinit var scaleGestureDetector: ScaleGestureDetector
    private var textScale = 1f
    private val baseTextSizes = HashMap<TextView, Float>()

    private lateinit var chargeLevel: TextView
    private lateinit var charging: TextView
    private lateinit var chargingSince: TextView
    private lateinit var current: TextView
    private lateinit var energy: TextView
    private lateinit var power: TextView
    private lateinit var temperature: TextView
    private lateinit var timeToFullCharge: TextView
    private lateinit var voltage: TextView

    private fun debug(msg: String) {
        Log.d(this::class.java.name, msg)
    }

    enum class Perm { Granted, Denied, NotAsked }

    private fun getPerm(name: String) : Perm {
        val settings = getSharedPreferences(settingsName, MODE_PRIVATE)
        val perm =
            if (checkSelfPermission(name) == PackageManager.PERMISSION_GRANTED)
                Perm.Granted
            else if (settings.getBoolean("${name}_ASKED", false))
                Perm.Denied
            else
                Perm.NotAsked

        debug("getPerm($name) = $perm")

        return perm
    }

    private fun requestPerm(name: String) {
        debug("requestPerm($name)")
        getSharedPreferences(settingsName, MODE_PRIVATE)
            .edit()
            .putBoolean("${name}_ASKED", true)
            .apply()
        requestPermissions(arrayOf(name), 0)
    }

    inner class BatteryDataReceiver : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            debug("BatteryDataReceiver.onReceive()")

            if (intent == null)
                return

            val ind = getString(R.string.indeterminate)

            chargeLevel.text = intent.getStringExtra("chargeLevel") ?: ind
            charging.text = intent.getStringExtra("charging") ?: ind
            chargingSince.text = intent.getStringExtra("chargingSince") ?: ind
            current.text = intent.getStringExtra("current") ?: ind
            energy.text = intent.getStringExtra("energy") ?: ind
            power.text = intent.getStringExtra("power") ?: ind
            temperature.text = intent.getStringExtra("temperature") ?: ind
            timeToFullCharge.text = intent.getStringExtra("timeToFullCharge") ?: ind
            voltage.text = intent.getStringExtra("voltage") ?: ind
        }
    }

    private fun serviceRunning(): Boolean {
        val serviceName = StatusService::class.java.name
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        for (info in activityManager.getRunningServices(Int.MAX_VALUE)) {
            if (info.service.className == serviceName) {
                return true
            }
        }

        return false
    }

    private fun initUi() {
        setContentView(R.layout.activity_main)

        textScale = getSharedPreferences(settingsName, MODE_PRIVATE)
            .getFloat("textScale", 1f)
        scaleGestureDetector = ScaleGestureDetector(this,
            object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
                override fun onScale(detector: ScaleGestureDetector): Boolean {
                    textScale = (textScale * detector.scaleFactor).coerceIn(0.75f, 2f)
                    applyTextScale(findViewById(android.R.id.content))
                    getSharedPreferences(settingsName, MODE_PRIVATE)
                        .edit()
                        .putFloat("textScale", textScale)
                        .apply()
                    return true
                }
            })
        applyTextScale(findViewById(android.R.id.content))

        chargeLevel = findViewById(R.id.chargeLevel)
        charging = findViewById(R.id.charging)
        chargingSince = findViewById(R.id.chargingSince)
        current = findViewById(R.id.current)
        energy = findViewById(R.id.energy)
        power = findViewById(R.id.power)
        temperature = findViewById(R.id.temperature)
        timeToFullCharge = findViewById(R.id.timeToFullCharge)
        voltage = findViewById(R.id.voltage)
    }

    private fun applyTextScale(view: View) {
        if (view is TextView) {
            val baseSize = baseTextSizes.getOrPut(view) {
                view.textSize / resources.displayMetrics.scaledDensity
            }
            view.setTextSize(TypedValue.COMPLEX_UNIT_SP, baseSize * textScale)
        }

        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                applyTextScale(view.getChildAt(index))
            }
        }
    }


    private fun init() {
        if (getPerm(permission.POST_NOTIFICATIONS) == Perm.NotAsked)
            requestPerm(permission.POST_NOTIFICATIONS)

        if (!serviceRunning())
            startForegroundService(Intent(this, StatusService::class.java))

        initUi()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        debug("onCreate()")

        super.onCreate(savedInstanceState)

        init()
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        scaleGestureDetector.onTouchEvent(event)
        return super.dispatchTouchEvent(event)
    }

    override fun onDestroy() {
        debug("onDestroy()")

        super.onDestroy()
    }

    override fun onPause() {
        debug("onPause()")

        unregisterReceiver(batteryReceiver)

        super.onPause()
    }

    override fun onResume() {
        debug("onResume()")

        super.onResume()

        registerReceiver(batteryReceiver, IntentFilter(batteryDataResp), RECEIVER_NOT_EXPORTED)
        sendBroadcast(Intent().setPackage(packageName).setAction(batteryDataReq))
    }

    fun onSettings(view: View) {
        startActivity(Intent(this, SettingsActivity::class.java))
    }
}
