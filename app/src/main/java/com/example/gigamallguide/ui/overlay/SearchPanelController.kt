package com.example.gigamallguide.ui.overlay

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Typeface
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.PathInterpolator
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.example.gigamallguide.R
import com.example.gigamallguide.model.Booth
import com.example.gigamallguide.model.MallFilterCriteria
import com.example.gigamallguide.ui.map.BoothColors
import com.google.android.material.card.MaterialCardView

// Manages the search input bar, ranked dropdown results, and active filter summary strip.
class SearchPanelController(rootView: View) {

    private val context = rootView.context
    private val searchBarCard: View = rootView.findViewById(R.id.searchBarCard)
    private val etSearch: EditText = rootView.findViewById(R.id.etSearch)
    private val btnClearSearch: ImageButton = rootView.findViewById(R.id.btnClearSearch)
    private val btnSearchFilter: ImageButton = rootView.findViewById(R.id.btnSearchFilter)
    private val tvFilterBadge: TextView = rootView.findViewById(R.id.tvFilterBadge)
    private val activeFilterBar: View = rootView.findViewById(R.id.activeFilterBar)
    private val tvActiveFilterCount: TextView = rootView.findViewById(R.id.tvActiveFilterCount)
    private val activeFilterChipsContainer: LinearLayout = rootView.findViewById(R.id.activeFilterChipsContainer)
    private val btnQuickClearFilter: TextView = rootView.findViewById(R.id.btnQuickClearFilter)
    private val searchResultsCard: View = rootView.findViewById(R.id.searchResultsCard)
    private val tvSearchResultHeader: TextView = rootView.findViewById(R.id.tvSearchResultHeader)
    private val searchResultsScroll: View = rootView.findViewById(R.id.searchResultsScroll)
    private val searchResultsContainer: LinearLayout = rootView.findViewById(R.id.searchResultsContainer)
    private val searchEmptyView: View = rootView.findViewById(R.id.searchEmptyView)

    private var isDropdownOpen = false
    private var suppressTextChange = false
    private var pendingDebounce: Runnable? = null
    private var lastDropdownSignature: String? = null
    private var isHidingFilterBar = false
    private val animInterpolator = PathInterpolator(0.2f, 0f, 0f, 1f)
    private val isLandscape: Boolean
        get() = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private var onQueryChangedCallback: ((String) -> Unit)? = null
    private var onClearAllCallback: (() -> Unit)? = null
    private var onResultClickedCallback: ((Booth) -> Unit)? = null

    fun setup(
        onQueryChanged: (String) -> Unit,
        onOpenFilter: () -> Unit,
        onClearAll: () -> Unit,
        onResultClicked: (Booth) -> Unit
    ) {
        onQueryChangedCallback = onQueryChanged
        onClearAllCallback = onClearAll
        onResultClickedCallback = onResultClicked

        val debounceTask = Runnable {
            onQueryChangedCallback?.invoke(etSearch.text?.toString().orEmpty())
        }
        pendingDebounce = debounceTask

        etSearch.doAfterTextChanged { editable ->
            if (suppressTextChange) return@doAfterTextChanged
            val text = editable?.toString().orEmpty()
            updateClearButtonVisibility(text.isNotEmpty())
            isDropdownOpen = text.isNotEmpty() && etSearch.hasFocus()
            etSearch.removeCallbacks(debounceTask)
            etSearch.postDelayed(debounceTask, DEBOUNCE_MS)
        }

        etSearch.setOnFocusChangeListener { _, hasFocus ->
            if (suppressTextChange) return@setOnFocusChangeListener
            val query = etSearch.text?.toString().orEmpty()
            isDropdownOpen = hasFocus && query.isNotBlank()
            etSearch.removeCallbacks(debounceTask)
            onQueryChangedCallback?.invoke(query)
        }

        etSearch.setOnEditorActionListener { _, actionId, event ->
            val isSearchAction = actionId == EditorInfo.IME_ACTION_SEARCH
            val isEnterDown = event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN
            if (isSearchAction || isEnterDown) {
                hideKeyboard()
                isDropdownOpen = etSearch.text?.isNotBlank() == true
                etSearch.removeCallbacks(debounceTask)
                onQueryChangedCallback?.invoke(etSearch.text?.toString().orEmpty())
                true
            } else {
                false
            }
        }

        btnClearSearch.setOnClickListener {
            setQuerySilently("")
            isDropdownOpen = false
            hideKeyboard()
            etSearch.clearFocus()
            onQueryChangedCallback?.invoke("")
        }

        btnSearchFilter.setOnClickListener {
            dismissFocus()
            onOpenFilter()
        }

        btnQuickClearFilter.setOnClickListener {
            setQuerySilently("")
            isDropdownOpen = false
            hideKeyboard()
            etSearch.clearFocus()
            onClearAllCallback?.invoke()
        }
    }

    fun setQuerySilently(query: String) {
        pendingDebounce?.let { etSearch.removeCallbacks(it) }
        suppressTextChange = true
        if (etSearch.text?.toString() != query) {
            etSearch.setText(query)
            etSearch.setSelection(query.length)
        }
        updateClearButtonVisibility(query.isNotEmpty())
        suppressTextChange = false
    }

    fun renderState(
        query: String,
        criteria: MallFilterCriteria,
        matched: List<Booth>,
        favoriteIds: Set<String>
    ) {
        val filterCount = criteria.selectedFilterCount
        tvFilterBadge.visibility = if (filterCount > 0) View.VISIBLE else View.GONE
        if (filterCount > 0) {
            tvFilterBadge.text = filterCount.toString()
        }

        updateActiveFilterBar(query, criteria, matched)
        updateDropdown(matched, favoriteIds)
    }

    fun dismissFocus() {
        if (isDropdownOpen) {
            isDropdownOpen = false
            searchResultsCard.visibility = View.GONE
        }
        etSearch.clearFocus()
        hideKeyboard()
    }

    fun applyInsets(marginHorizontalLeft: Int, marginHorizontalRight: Int) {
        val density = context.resources.displayMetrics.density
        if (isLandscape) {
            activeFilterBar.setPadding(0, 0, 0, (4f * density).toInt())
            return
        }

        (searchBarCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
            marginStart = marginHorizontalLeft
            marginEnd = marginHorizontalRight
        }
        searchBarCard.requestLayout()

        activeFilterBar.setPadding(
            marginHorizontalLeft,
            0,
            marginHorizontalRight,
            (6f * density).toInt()
        )

        (searchResultsCard.layoutParams as ViewGroup.MarginLayoutParams).apply {
            marginStart = marginHorizontalLeft
            marginEnd = marginHorizontalRight
        }
    }

    fun alignDropdownToSearchBar(searchBarLeft: Int, searchBarWidth: Int) {
        if (searchBarWidth <= 0) return
        val lp = searchResultsCard.layoutParams as? ViewGroup.MarginLayoutParams ?: return
        val needsUpdate = lp.width != searchBarWidth || lp.marginStart != searchBarLeft || lp.marginEnd != 0
        if (needsUpdate) {
            lp.width = searchBarWidth
            lp.marginStart = searchBarLeft
            lp.marginEnd = 0
            searchResultsCard.layoutParams = lp
        }
    }

    fun updateDropdownTopMargin(topMarginPx: Int) {
        val lp = searchResultsCard.layoutParams as ViewGroup.MarginLayoutParams
        if (lp.topMargin != topMarginPx) {
            lp.topMargin = topMarginPx
            searchResultsCard.layoutParams = lp
        }
    }

    fun release() {
        pendingDebounce?.let { etSearch.removeCallbacks(it) }
        activeFilterBar.animate().cancel()
    }

    private fun updateClearButtonVisibility(hasText: Boolean) {
        btnClearSearch.isEnabled = hasText
        btnClearSearch.visibility = if (hasText) View.VISIBLE else View.INVISIBLE
    }

    private fun updateActiveFilterBar(
        query: String,
        criteria: MallFilterCriteria,
        matched: List<Booth>
    ) {
        val hasQueryOrFilter = criteria.isActive || query.isNotBlank()
        // Keep topOverlayContainer height steady while typing in the IME dropdown.
        val showBar = hasQueryOrFilter && !isDropdownOpen
        if (!showBar) {
            if (!isDropdownOpen && activeFilterBar.visibility == View.VISIBLE && activeFilterBar.isLaidOut) {
                if (!isHidingFilterBar) {
                    isHidingFilterBar = true
                    activeFilterBar.animate().cancel()
                    activeFilterBar.animate()
                        .alpha(0f)
                        .setDuration(130L)
                        .setInterpolator(animInterpolator)
                        .withEndAction {
                            isHidingFilterBar = false
                            activeFilterBar.visibility = View.GONE
                            activeFilterBar.alpha = 1f
                        }
                        .start()
                }
            } else {
                activeFilterBar.animate().cancel()
                isHidingFilterBar = false
                activeFilterBar.visibility = View.GONE
                activeFilterBar.alpha = 1f
            }
            return
        }

        activeFilterBar.animate().cancel()
        isHidingFilterBar = false
        val wasHidden = activeFilterBar.visibility != View.VISIBLE
        activeFilterBar.visibility = View.VISIBLE
        if (wasHidden && searchBarCard.isLaidOut) {
            activeFilterBar.alpha = 0f
            activeFilterBar.animate()
                .alpha(1f)
                .setDuration(160L)
                .setInterpolator(animInterpolator)
                .start()
        } else {
            activeFilterBar.alpha = 1f
        }
        if (matched.isEmpty()) {
            tvActiveFilterCount.text = context.getString(R.string.label_no_results)
            tvActiveFilterCount.setTextColor(ContextCompat.getColor(context, R.color.tile_red_icon))
        } else {
            tvActiveFilterCount.text = context.getString(R.string.label_results_count, matched.size)
            tvActiveFilterCount.setTextColor(ContextCompat.getColor(context, R.color.brand_ink))
        }

        activeFilterChipsContainer.removeAllViews()
        val density = context.resources.displayMetrics.density
        val labels = buildList {
            if (query.isNotBlank()) add("\"${query.trim()}\"")
            addAll(criteria.activeLabels())
        }
        val bgColor = ContextCompat.getColor(context, R.color.brand_filter_bg)
        val textColor = ContextCompat.getColor(context, R.color.brand_plum_mid)

        labels.forEach { label ->
            val pill = TextView(context).apply {
                text = label
                textSize = 11f
                setTypeface(null, Typeface.BOLD)
                setTextColor(textColor)
                setBackgroundResource(R.drawable.bg_filter_reset_btn)
                backgroundTintList = ColorStateList.valueOf(bgColor)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(
                    (10f * density).toInt(),
                    (4f * density).toInt(),
                    (10f * density).toInt(),
                    (4f * density).toInt()
                )
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (26f * density).toInt()
                ).apply {
                    marginEnd = (6f * density).toInt()
                }
            }
            activeFilterChipsContainer.addView(pill)
        }
    }

    private fun updateDropdown(matched: List<Booth>, favoriteIds: Set<String>) {
        if (!isDropdownOpen) {
            lastDropdownSignature = null
            searchResultsCard.visibility = View.GONE
            return
        }

        val visibleItems = matched.take(MAX_SEARCH_RESULTS)
        val signature = buildString {
            append(matched.size)
            append('|')
            visibleItems.forEach { booth ->
                append(booth.id)
                if (booth.id in favoriteIds) append('*')
                append(',')
            }
        }
        if (signature == lastDropdownSignature && searchResultsCard.visibility == View.VISIBLE) {
            return
        }
        lastDropdownSignature = signature

        searchResultsCard.visibility = View.VISIBLE
        searchResultsContainer.removeAllViews()

        if (matched.isEmpty()) {
            tvSearchResultHeader.text = context.getString(R.string.label_results_count, 0)
            searchResultsScroll.visibility = View.GONE
            searchEmptyView.visibility = View.VISIBLE
            return
        }

        searchEmptyView.visibility = View.GONE
        searchResultsScroll.visibility = View.VISIBLE
        tvSearchResultHeader.text = context.getString(R.string.label_results_count, matched.size)

        val inflater = LayoutInflater.from(context)
        val density = context.resources.displayMetrics.density
        val dividerColor = ContextCompat.getColor(context, R.color.brand_sheet_border)

        visibleItems.forEachIndexed { idx, booth ->
            val row = inflater.inflate(R.layout.item_search_result, searchResultsContainer, false)
            val cardCode = row.findViewById<MaterialCardView>(R.id.cardResultCode)
            val tvCode = row.findViewById<TextView>(R.id.tvResultCode)
            val tvName = row.findViewById<TextView>(R.id.tvResultName)
            val tvMeta = row.findViewById<TextView>(R.id.tvResultMeta)
            val ivFav = row.findViewById<ImageView>(R.id.ivResultFavorite)
            val tvStatus = row.findViewById<TextView>(R.id.tvResultStatus)

            val palette = BoothColors.paletteOf(booth)
            cardCode.setCardBackgroundColor(palette.fill)
            cardCode.strokeColor = palette.stroke
            tvCode.text = booth.code
            tvName.text = booth.name
            tvMeta.text = "${booth.floor.code} • ${booth.zone.title} • ${booth.category.displayName}"
            ivFav.visibility = if (booth.id in favoriteIds) View.VISIBLE else View.GONE
            tvStatus.text = booth.status.displayName
            tvStatus.setTextColor(BoothSheetController.statusColorsOf(context, booth.status).second)

            row.setOnClickListener {
                dismissFocus()
                onResultClickedCallback?.invoke(booth)
            }
            searchResultsContainer.addView(row)

            if (idx < visibleItems.lastIndex) {
                val div = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        (1f * density).toInt().coerceAtLeast(1)
                    ).apply {
                        marginStart = (14f * density).toInt()
                        marginEnd = (14f * density).toInt()
                    }
                    setBackgroundColor(dividerColor)
                }
                searchResultsContainer.addView(div)
            }
        }

        searchResultsScroll.post {
            val maxRatio = if (isLandscape) 0.58f else 0.40f
            val maxH = (context.resources.displayMetrics.heightPixels * maxRatio).toInt()
            val desiredH = searchResultsContainer.height
            val lp = searchResultsScroll.layoutParams
            lp.height = if (desiredH > maxH) maxH else LinearLayout.LayoutParams.WRAP_CONTENT
            searchResultsScroll.layoutParams = lp
        }
    }

    private fun hideKeyboard() {
        val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        imm?.hideSoftInputFromWindow(etSearch.windowToken, 0)
    }

    companion object {
        private const val DEBOUNCE_MS = 180L
        private const val MAX_SEARCH_RESULTS = 25
    }
}
