package com.jorgenascimento.droidcontrol

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.jorgenascimento.droidcontrol.databinding.ActivityDeviceListBinding
import kotlinx.coroutines.launch

class DeviceListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDeviceListBinding
    private lateinit var settingsManager: SettingsManager
    private val bluetoothAdapter: BluetoothAdapter? by lazy {
        val bluetoothManager = getSystemService(BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothManager.adapter
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDeviceListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        settingsManager = SettingsManager(this)
        binding.devicesRecyclerView.layoutManager = LinearLayoutManager(this)

        val pairedDevices = getPairedBluetoothDevices()
        if (pairedDevices.isEmpty()) {
            Toast.makeText(this, getString(R.string.device_list_no_devices_found), Toast.LENGTH_LONG).show()
        }

        val adapter = DeviceAdapter(pairedDevices) { selectedDevice ->
            lifecycleScope.launch {
                val deviceName = try {
                    selectedDevice.name
                } catch (_: SecurityException) {
                    selectedDevice.address
                }
                settingsManager.setTargetDevice(deviceName, selectedDevice.address)
                Toast.makeText(
                    this@DeviceListActivity,
                    getString(R.string.device_list_target_set, deviceName),
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            }
        }
        binding.devicesRecyclerView.adapter = adapter
    }

    private fun getPairedBluetoothDevices(): List<BluetoothDevice> {
        if (bluetoothAdapter == null || !bluetoothAdapter!!.isEnabled) {
            Toast.makeText(this, getString(R.string.device_list_bt_not_enabled), Toast.LENGTH_SHORT).show()
            return emptyList()
        }
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
            Toast.makeText(this, getString(R.string.device_list_permission_denied), Toast.LENGTH_SHORT).show()
            return emptyList()
        }
        return try {
            bluetoothAdapter!!.bondedDevices.toList()
        } catch (_: SecurityException) {
            Toast.makeText(this, getString(R.string.device_list_error_fetching_devices), Toast.LENGTH_SHORT).show()
            emptyList()
        }
    }
}


class DeviceAdapter(
    private val devices: List<BluetoothDevice>,
    private val onItemClicked: (BluetoothDevice) -> Unit
) : RecyclerView.Adapter<DeviceAdapter.DeviceViewHolder>() {

    class DeviceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val nameTextView: TextView = view.findViewById(R.id.device_name)
        val addressTextView: TextView = view.findViewById(R.id.device_address)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DeviceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.list_item_device, parent, false)
        return DeviceViewHolder(view)
    }

    override fun onBindViewHolder(holder: DeviceViewHolder, position: Int) {
        val device = devices[position]

        try {
            holder.nameTextView.text = device.name ?: holder.itemView.context.getString(R.string.device_list_unknown_name)
            holder.addressTextView.text = device.address
        } catch (_: SecurityException) {
            Log.e("DeviceAdapter", "SecurityException ao acessar dados do dispositivo.")
            holder.nameTextView.text = device.address
            holder.addressTextView.text = holder.itemView.context.getString(R.string.device_list_permission_denied_for_name)
        }

        holder.itemView.setOnClickListener {
            onItemClicked(device)
        }
    }

    override fun getItemCount() = devices.size
}