package com.example.ui.adapters

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.R
import com.example.data.local.entity.DeliveryAddressEntity
import com.example.data.local.entity.OrderItemEntity
import com.example.data.local.entity.OrderStatusHistoryEntity
import com.example.data.local.entity.OrderWithDetails
import com.example.data.model.OrderStatus
import com.example.data.model.PaymentStatus
import com.example.databinding.ItemAddressCardBinding
import com.example.databinding.ItemColorSwatchBinding
import com.example.databinding.ItemOrderCardBinding
import com.example.databinding.ItemOrderLineBinding
import com.example.databinding.ItemStatusTimelineBinding
import com.example.ui.common.Formatters

class OrderListAdapter(
    private val onOrderClick: (Long) -> Unit
) : ListAdapter<OrderWithDetails, OrderListAdapter.OrderViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): OrderViewHolder =
        OrderViewHolder(ItemOrderCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: OrderViewHolder, position: Int) = holder.bind(getItem(position))

    inner class OrderViewHolder(private val binding: ItemOrderCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(entry: OrderWithDetails) {
            val ctx = binding.root.context
            val order = entry.order
            val status = OrderStatus.fromName(order.orderStatus)
            val payStatus = PaymentStatus.entries.firstOrNull { it.name == order.paymentStatus }
                ?: PaymentStatus.PENDING_COD

            binding.tvOrderCardNumber.text = if (order.isDemoOrder) {
                "${order.orderNumber} (Demo)"
            } else {
                order.orderNumber
            }
            binding.tvOrderCardTotal.text = Formatters.formatInr(order.grandTotal)
            val totalQty = entry.items.sumOf { it.quantity }
            binding.tvOrderCardDateAndItems.text =
                "${Formatters.formatDateTime(order.createdAt)} • $totalQty item(s)"
            binding.tvOrderCardStatus.text = status.displayName
            binding.tvOrderCardCodStatus.text = "COD: ${payStatus.displayName}"

            if (payStatus == PaymentStatus.COLLECTED_CONFIRMED) {
                binding.tvOrderCardCodStatus.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_success_bg))
                binding.tvOrderCardCodStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_success_fg))
            } else if (status == OrderStatus.CANCELLED) {
                binding.tvOrderCardCodStatus.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_error_bg))
                binding.tvOrderCardCodStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_error_fg))
            } else {
                binding.tvOrderCardCodStatus.setBackgroundColor(ContextCompat.getColor(ctx, R.color.status_warning_bg))
                binding.tvOrderCardCodStatus.setTextColor(ContextCompat.getColor(ctx, R.color.status_warning_fg))
            }

            binding.root.setOnClickListener { onOrderClick(order.id) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<OrderWithDetails>() {
            override fun areItemsTheSame(a: OrderWithDetails, b: OrderWithDetails): Boolean =
                a.order.id == b.order.id

            override fun areContentsTheSame(a: OrderWithDetails, b: OrderWithDetails): Boolean = a == b
        }
    }
}

class OrderLineAdapter(
    private val items: List<OrderItemEntity>,
    private val isIntraState: Boolean
) : RecyclerView.Adapter<OrderLineAdapter.LineViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LineViewHolder =
        LineViewHolder(ItemOrderLineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: LineViewHolder, position: Int) = holder.bind(items[position])

    override fun getItemCount(): Int = items.size

    inner class LineViewHolder(private val binding: ItemOrderLineBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(item: OrderItemEntity) {
            binding.tvLineName.text = "${item.productName} × ${item.quantity}"
            binding.tvLineTotal.text = Formatters.formatInr(item.lineTotalInclTax)
            val taxPart = if (item.gstRatePercent <= 0.0) {
                "GST 0% (Exempt)"
            } else if (isIntraState) {
                "GST ${item.gstRatePercent.toInt()}% (CGST ${Formatters.formatInr(item.cgstAmount)} + SGST ${Formatters.formatInr(item.sgstAmount)})"
            } else {
                "IGST ${item.gstRatePercent.toInt()}% (${Formatters.formatInr(item.igstAmount)})"
            }
            binding.tvLineMeta.text =
                "${item.unitLabel} • HSN ${item.hsnCode} • Taxable ${Formatters.formatInr(item.taxableValue)}\n$taxPart"
        }
    }
}

class StatusTimelineAdapter(
    private val history: List<OrderStatusHistoryEntity>
) : RecyclerView.Adapter<StatusTimelineAdapter.TimelineViewHolder>() {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TimelineViewHolder =
        TimelineViewHolder(ItemStatusTimelineBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: TimelineViewHolder, position: Int) = holder.bind(history[position])

    override fun getItemCount(): Int = history.size

    inner class TimelineViewHolder(private val binding: ItemStatusTimelineBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(entry: OrderStatusHistoryEntity) {
            val isCodPaymentEvent = entry.note.contains("Cash on Delivery amount collected", ignoreCase = true) ||
                entry.note.contains("COD payment collected", ignoreCase = true)
            binding.tvTimelineStatus.text = if (isCodPaymentEvent) {
                "COD Payment Collected"
            } else {
                OrderStatus.fromName(entry.status).displayName
            }
            binding.tvTimelineNote.text = entry.note
            binding.tvTimelineTime.text = Formatters.formatDateTime(entry.timestamp)
        }
    }
}

class AddressAdapter(
    private val isSelectionMode: Boolean,
    private val onSelect: (DeliveryAddressEntity) -> Unit,
    private val onSetDefault: (DeliveryAddressEntity) -> Unit,
    private val onEdit: (DeliveryAddressEntity) -> Unit,
    private val onDelete: (DeliveryAddressEntity) -> Unit
) : ListAdapter<DeliveryAddressEntity, AddressAdapter.AddressViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AddressViewHolder =
        AddressViewHolder(ItemAddressCardBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: AddressViewHolder, position: Int) = holder.bind(getItem(position))

    inner class AddressViewHolder(private val binding: ItemAddressCardBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(address: DeliveryAddressEntity) {
            binding.tvAddressLabel.text = address.label.ifBlank { "Delivery Address" }
            binding.tvDefaultBadge.visibility = if (address.isDefault) View.VISIBLE else View.GONE
            binding.tvAddressRecipient.text = "${address.recipientName} • ${address.phoneNumber}"
            binding.tvAddressFull.text = address.formattedAddress()

            binding.btnAddressSetDefault.visibility = if (address.isDefault) View.GONE else View.VISIBLE
            binding.btnAddressSetDefault.setOnClickListener { onSetDefault(address) }
            binding.btnAddressEdit.setOnClickListener { onEdit(address) }
            binding.btnAddressDelete.setOnClickListener { onDelete(address) }
            binding.root.setOnClickListener {
                if (isSelectionMode) onSelect(address) else onEdit(address)
            }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<DeliveryAddressEntity>() {
            override fun areItemsTheSame(a: DeliveryAddressEntity, b: DeliveryAddressEntity): Boolean = a.id == b.id
            override fun areContentsTheSame(a: DeliveryAddressEntity, b: DeliveryAddressEntity): Boolean = a == b
        }
    }
}

data class ColorSwatchOption(
    val key: String,
    val label: String,
    val colorRes: Int,
    val isSelected: Boolean
)

class ColorSwatchAdapter(
    private val onSelect: (ColorSwatchOption) -> Unit
) : ListAdapter<ColorSwatchOption, ColorSwatchAdapter.SwatchViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SwatchViewHolder =
        SwatchViewHolder(ItemColorSwatchBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: SwatchViewHolder, position: Int) = holder.bind(getItem(position))

    inner class SwatchViewHolder(private val binding: ItemColorSwatchBinding) :
        RecyclerView.ViewHolder(binding.root) {
        fun bind(option: ColorSwatchOption) {
            val ctx = binding.root.context
            val swatchColor = ContextCompat.getColor(ctx, option.colorRes)
            binding.viewSwatchCircle.setCardBackgroundColor(swatchColor)
            binding.ivSwatchCheck.visibility = if (option.isSelected) View.VISIBLE else View.GONE
            binding.tvSwatchName.text = option.label
            binding.cardSwatch.strokeWidth = if (option.isSelected) 4 else 1
            binding.cardSwatch.strokeColor = if (option.isSelected) {
                swatchColor
            } else {
                ContextCompat.getColor(ctx, R.color.md_theme_outlineVariant)
            }
            binding.root.contentDescription = "${option.label} color"
            binding.root.setOnClickListener { onSelect(option) }
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ColorSwatchOption>() {
            override fun areItemsTheSame(a: ColorSwatchOption, b: ColorSwatchOption): Boolean = a.key == b.key
            override fun areContentsTheSame(a: ColorSwatchOption, b: ColorSwatchOption): Boolean = a == b
        }
    }
}
