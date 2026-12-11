package com.darkbrotherz.rcrobocontrolpro.ui.shop

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.data.model.Product
import com.darkbrotherz.rcrobocontrolpro.data.remote.ShopApiClient

class StoreAdapter(
    private var productList: List<Product>,
    private val onItemClick: (Product) -> Unit,
    private val onAddToCart: (Product) -> Unit
) : RecyclerView.Adapter<StoreAdapter.StoreViewHolder>() {

    fun updateData(newList: List<Product>) {
        productList = newList
        notifyDataSetChanged()
    }

    class StoreViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgProduct: ImageView = view.findViewById(R.id.imgProduct)
        val txtProductName: TextView = view.findViewById(R.id.txtProductName)
        val txtProductDescription: TextView = view.findViewById(R.id.txtProductDescription)
        val txtProductPrice: TextView = view.findViewById(R.id.txtProductPrice)
        val btnAddToCart: Button = view.findViewById(R.id.btnAddToCart)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StoreViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_store_product, parent, false)
        return StoreViewHolder(view)
    }

    override fun onBindViewHolder(holder: StoreViewHolder, position: Int) {
        val product = productList[position]
        holder.txtProductName.text = product.title
        holder.txtProductDescription.text = product.description
        holder.txtProductPrice.text = product.price

        val imageUrl = ShopApiClient.resolveImageUrl(product.image_url)
        if (imageUrl != null) {
            Glide.with(holder.imgProduct.context)
                .load(imageUrl)
                .centerCrop()
                .into(holder.imgProduct)
        } else {
            holder.imgProduct.setImageResource(R.drawable.ic_robot)
        }

        holder.itemView.setOnClickListener { onItemClick(product) }
        holder.btnAddToCart.setOnClickListener { onAddToCart(product) }
    }

    override fun getItemCount(): Int = productList.size
}
