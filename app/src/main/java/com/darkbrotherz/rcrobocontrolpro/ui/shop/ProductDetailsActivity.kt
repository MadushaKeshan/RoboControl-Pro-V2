package com.darkbrotherz.rcrobocontrolpro.ui.shop

import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.data.model.Product
import com.darkbrotherz.rcrobocontrolpro.data.remote.ShopApiClient
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets

class ProductDetailsActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_product_details)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets(
            preserveMinimumExistingTop = true
        )

        val id = intent.getIntExtra("ID", 0)
        val name = intent.getStringExtra("NAME") ?: "No Name"
        val price = intent.getStringExtra("PRICE") ?: "0.00"
        val imageUrl = intent.getStringExtra("IMAGE_URL")
        val description = intent.getStringExtra("DESCRIPTION")
            ?: "High quality component for your Arduino projects."
        val category = intent.getStringExtra("CATEGORY")

        findViewById<TextView>(R.id.txtBigName).text = name
        findViewById<TextView>(R.id.txtBigPrice).text = price
        findViewById<TextView>(R.id.txtBigDescription).text = description

        val imgBig = findViewById<ImageView>(R.id.imgBigProduct)
        val imgSub1 = findViewById<ImageView>(R.id.imgSub1)
        val imgSub2 = findViewById<ImageView>(R.id.imgSub2)

        val fullImageUrl = ShopApiClient.resolveImageUrl(imageUrl)
        if (fullImageUrl != null) {
            Glide.with(this)
                .load(fullImageUrl)
                .fitCenter()
                .into(imgBig)

            Glide.with(this)
                .load(fullImageUrl)
                .centerCrop()
                .into(imgSub1)

            Glide.with(this)
                .load(fullImageUrl)
                .centerCrop()
                .into(imgSub2)
        } else {
            imgBig.setImageDrawable(null)
            imgSub1.setImageDrawable(null)
            imgSub2.setImageDrawable(null)
        }

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        findViewById<Button>(R.id.btnBigAddToCart).setOnClickListener {
            ShopApiClient.cartItems.add(
                Product(
                    id = id,
                    title = name,
                    description = description,
                    price = price,
                    image_url = imageUrl.orEmpty(),
                    category = category
                )
            )
            Toast.makeText(
                this,
                getString(R.string.msg_added_to_cart, name),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
