package com.location.control

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.location.control.model.DeviceInfo

class DeviceAdapter(
    private val devices: List<DeviceInfo>,
    private val onItemClick: (DeviceInfo) -> Unit,
    private val onItemLongClick: (DeviceInfo) -> Unit
) : RecyclerView.Adapter<DeviceAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDeviceId: TextView = view.findViewById(R.id.tvDeviceId)
        val tvStatus: TextView = view.findViewById(R.id.tvStatus)
        val tvLastUpdate: TextView = view.findViewById(R.id.tvLastUpdate)
        val tvBattery: TextView = view.findViewById(R.id.tvBattery)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_device, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val device = devices[position]
        
        holder.tvDeviceId.text = device.deviceId
        holder.tvStatus.text = if (device.isOnline) "Online" else "Offline"
        holder.tvStatus.setTextColor(
            if (device.isOnline) 
                holder.itemView.context.getColor(R.color.green)
            else 
                holder.itemView.context.getColor(R.color.gray)
        )
        
        if (device.lastUpdate > 0) {
            val dateFormat = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault())
            holder.tvLastUpdate.text = dateFormat.format(java.util.Date(device.lastUpdate))
        } else {
            holder.tvLastUpdate.text = "-"
        }
        
        holder.tvBattery.text = "${device.battery}%"
        
        holder.itemView.setOnClickListener {
            onItemClick(device)
        }
        
        holder.itemView.setOnLongClickListener {
            onItemLongClick(device)
            true
        }
    }

    override fun getItemCount(): Int = devices.size
}
