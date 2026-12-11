package com.darkbrotherz.rcrobocontrolpro.ui.shop

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.data.model.ApiResponse
import com.darkbrotherz.rcrobocontrolpro.data.model.Product
import com.darkbrotherz.rcrobocontrolpro.data.remote.ShopApiClient
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets
import com.darkbrotherz.rcrobocontrolpro.ui.main.MainActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.floatingactionbutton.FloatingActionButton
import retrofit2.Call
import retrofit2.Callback
import retrofit2.Response

class ShopFragment : Fragment() {

    private lateinit var storeRecyclerView: RecyclerView
    private lateinit var storeAdapter: StoreAdapter
    private val allProductsList = mutableListOf<Product>()
    private val filteredList = mutableListOf<Product>()

    private var currentCategory = ""
    private var currentQuery = ""
    private var activeCall: Call<ApiResponse>? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_shop, container, false)
        (view as? ViewGroup)?.getChildAt(0)?.applySystemBarPaddingInsets(
            applyBottom = false,
            preserveMinimumExistingTop = true
        )

        val btnBack = view.findViewById<ImageView>(R.id.btnBack)
        val btnCart = view.findViewById<ImageView>(R.id.btnCart)
        val etSearch = view.findViewById<EditText>(R.id.etSearch)
        val btnAdminPanel = view.findViewById<FloatingActionButton>(R.id.btnAdminPanel)

        btnBack?.setOnClickListener {
            (activity as? MainActivity)?.navigateToControlTab()
                ?: requireActivity().onBackPressedDispatcher.onBackPressed()
        }
        btnCart?.setOnClickListener {
            showCartDialog()
        }
        btnAdminPanel?.setOnClickListener {
            val adminUrl = ShopApiClient.adminPanelUrl()
            if (adminUrl != null) {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(adminUrl)))
            } else {
                Toast.makeText(
                    requireContext(),
                    getString(R.string.msg_shop_not_configured),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val btnFilterAll = view.findViewById<TextView>(R.id.btnFilterAll)
        val btnFilterBoards = view.findViewById<TextView>(R.id.btnFilterBoards)
        val btnFilterSensors = view.findViewById<TextView>(R.id.btnFilterSensors)

        btnFilterAll?.setOnClickListener { currentCategory = ""; updateFilteredList() }
        btnFilterBoards?.setOnClickListener { currentCategory = "Boards"; updateFilteredList() }
        btnFilterSensors?.setOnClickListener { currentCategory = "Sensors"; updateFilteredList() }

        etSearch?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                currentQuery = s.toString()
                updateFilteredList()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        storeRecyclerView = view.findViewById(R.id.storeRecyclerView)
        storeRecyclerView.layoutManager = LinearLayoutManager(requireContext())

        storeAdapter = StoreAdapter(
            filteredList,
            { product ->
                val intent = Intent(requireContext(), ProductDetailsActivity::class.java)
                intent.putExtra("ID", product.id)
                intent.putExtra("NAME", product.title)
                intent.putExtra("PRICE", product.price)
                intent.putExtra("IMAGE_URL", product.image_url)
                intent.putExtra("DESCRIPTION", product.description)
                intent.putExtra("CATEGORY", product.category)
                startActivity(intent)
            },
            { product ->
                ShopApiClient.cartItems.add(product)
                Toast.makeText(
                    requireContext(),
                    getString(R.string.msg_added_to_cart, product.title),
                    Toast.LENGTH_SHORT
                ).show()
            }
        )
        storeRecyclerView.adapter = storeAdapter

        fetchProducts()

        return view
    }

    override fun onDestroyView() {
        super.onDestroyView()
        activeCall?.cancel()
        activeCall = null
    }

    private fun fetchProducts() {
        val apiService = ShopApiClient.apiService
        if (apiService == null) {
            Log.i("SHOP_API", "Shop base URL not configured; skipping remote fetch.")
            return
        }

        activeCall?.cancel()
        val call = apiService.getProducts()
        activeCall = call

        call.enqueue(object : Callback<ApiResponse> {
            override fun onResponse(call: Call<ApiResponse>, response: Response<ApiResponse>) {
                if (!isAdded) return
                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        allProductsList.clear()
                        allProductsList.addAll(apiResponse.data)
                        updateFilteredList()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "Server error: ${apiResponse?.status}",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Error code: ${response.code()}",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }

            override fun onFailure(call: Call<ApiResponse>, t: Throwable) {
                if (!isAdded || call.isCanceled) return
                Log.e("API_FAILURE", "Network error: ${t.message}")
                Toast.makeText(
                    requireContext(),
                    "Network Error. Check your connection.",
                    Toast.LENGTH_LONG
                ).show()
            }
        })
    }

    private fun showCartDialog() {
        val dialog = BottomSheetDialog(requireContext())
        val cartView = layoutInflater.inflate(R.layout.bottom_sheet_cart, null)
        val rvCart = cartView.findViewById<RecyclerView>(R.id.rvCartItems)
        val txtEmpty = cartView.findViewById<TextView>(R.id.txtCartEmpty)

        if (ShopApiClient.cartItems.isEmpty()) {
            txtEmpty.visibility = View.VISIBLE
            rvCart.visibility = View.GONE
        } else {
            txtEmpty.visibility = View.GONE
            rvCart.visibility = View.VISIBLE
            rvCart.layoutManager = LinearLayoutManager(requireContext())
            rvCart.adapter = CartAdapter(ShopApiClient.cartItems)
        }

        dialog.setContentView(cartView)
        dialog.show()
    }

    private fun updateFilteredList() {
        filteredList.clear()
        val query = currentQuery.trim().lowercase()

        allProductsList.forEach { product ->
            val matchesCategory = currentCategory.isEmpty() ||
                (product.category != null && product.category.equals(currentCategory, ignoreCase = true))

            val matchesSearch = query.isEmpty() ||
                product.title.lowercase().contains(query) ||
                product.description.lowercase().contains(query)

            if (matchesCategory && matchesSearch) {
                filteredList.add(product)
            }
        }

        if (::storeAdapter.isInitialized) {
            storeAdapter.notifyDataSetChanged()
        }
    }
}
