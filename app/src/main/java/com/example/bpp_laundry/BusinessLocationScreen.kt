package com.example.bpp_laundry

import android.content.Context
import android.graphics.drawable.Drawable
import android.view.MotionEvent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.bpp_laundry.ui.layout.AppMainLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/* -------------------------------------------------------------------------- */
/*  Model                                                                     */
/* -------------------------------------------------------------------------- */

data class BusinessLocation(
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val village: String = "",      // kelurahan / desa
    val district: String = "",     // kecamatan
    val city: String = "",         // kota / kabupaten
    val province: String = "",
    val postalCode: String = "",
)

/** Titik awal peta bila lokasi usaha belum diatur (Pusat Kota Makassar). */
private val DefaultCenter = GeoPoint(-5.1477, 119.4327)
private const val ZoomDefault = 14.0
private const val ZoomPicked = 17.0
private val MapHeight = 320.dp
private val Inter: androidx.compose.ui.text.font.FontFamily = androidx.compose.ui.text.font.FontFamily.Default
private val CardShape = RoundedCornerShape(16.dp)

// Batas wilayah Makassar (Bounding Box: Barat 119.34, Utara -5.04, Timur 119.55, Selatan -5.26)
private const val MakassarViewbox = "119.3400,-5.0400,119.5500,-5.2600"
private val MakassarBoundingBox = org.osmdroid.util.BoundingBox(-5.0400, 119.5500, -5.2600, 119.3400)

/** User-Agent unik (dipakai osmdroid dan Nominatim). */
private const val AppUserAgent = "BPPLaundry/1.0 (akuntmbl922@gmail.com)"

/**
 * API key MapTiler dibaca dari local.properties melalui BuildConfig agar tidak tersimpan di kode atau repositori.
 */
private val MapTilerKey: String = BuildConfig.MAPTILER_API_KEY

/** Tile MapTiler "streets-v2" (fallback ke OSM Mapnik jika key belum diisi). */
private val MapTilerSource = object : OnlineTileSourceBase(
    "MapTiler", 0, 20, 256, ".png",
    arrayOf("https://api.maptiler.com/maps/streets-v2/"),
) {
    override fun getTileURLString(pMapTileIndex: Long): String =
        if (MapTilerKey.isNotBlank()) {
            baseUrl +
                    MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getX(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + ".png?key=" + MapTilerKey
        } else {
            "https://tile.openstreetmap.org/" +
                    MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getX(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + ".png"
        }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(SettingsColors.Surface)
            .border(1.dp, SettingsColors.BorderSoft, CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
            contentDescription = "Kembali",
            tint = SettingsColors.Text,
            modifier = Modifier.size(20.dp),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Nominatim (pencarian + reverse geocoding OpenStreetMap)                   */
/*  Kebijakan penggunaan: maks 1 request/detik, wajib User-Agent yang jelas,  */
/*  dilarang autocomplete saat mengetik -> pencarian hanya saat submit.       */
/* -------------------------------------------------------------------------- */

private object Nominatim {
    private const val BASE = "https://nominatim.openstreetmap.org"

    suspend fun search(query: String): List<BusinessLocation> = withContext(Dispatchers.IO) {
        val cleanQuery = if (!query.contains("makassar", ignoreCase = true)) "$query, Makassar" else query
        val q = URLEncoder.encode(cleanQuery, "UTF-8")
        // Membatasi pencarian dengan viewbox & bounded=1 agar respon query jauh lebih cepat dan akurat di area Makassar
        val body = get("$BASE/search?q=$q&format=jsonv2&addressdetails=1&limit=6&countrycodes=id&viewbox=$MakassarViewbox&bounded=1&accept-language=id")
        val arr = JSONArray(body)
        List(arr.length()) { parse(arr.getJSONObject(it)) }
    }

    suspend fun reverse(lat: Double, lon: Double): BusinessLocation? = withContext(Dispatchers.IO) {
        val body = get("$BASE/reverse?lat=$lat&lon=$lon&format=jsonv2&addressdetails=1&zoom=18&accept-language=id")
        val obj = JSONObject(body)
        if (obj.has("error")) null else parse(obj, lat, lon)
    }

    private fun get(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 5_000
            conn.readTimeout = 5_000
            conn.setRequestProperty("User-Agent", AppUserAgent)
            conn.setRequestProperty("Accept", "application/json")
            if (conn.responseCode !in 200..299) error("HTTP ${conn.responseCode}")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    /** [lat]/[lon] diisi saat reverse agar koordinat = titik yang diketuk pengguna. */
    private fun parse(o: JSONObject, lat: Double? = null, lon: Double? = null): BusinessLocation {
        val a = o.optJSONObject("address") ?: JSONObject()
        fun pick(vararg keys: String): String =
            keys.firstNotNullOfOrNull { k -> a.optString(k).takeIf { it.isNotBlank() } } ?: ""

        return BusinessLocation(
            latitude = lat ?: o.getString("lat").toDouble(),
            longitude = lon ?: o.getString("lon").toDouble(),
            address = o.optString("display_name"),
            village = pick("village", "suburb", "neighbourhood", "hamlet"),
            district = pick("city_district", "municipality", "subdistrict"),
            city = pick("city", "town", "county", "regency"),
            province = pick("state"),
            postalCode = pick("postcode"),
        )
    }
}

/* -------------------------------------------------------------------------- */
/*  Screen                                                                    */
/* -------------------------------------------------------------------------- */

@Composable
fun BusinessLocationScreen(
    savedLocation: BusinessLocation? = null,
    onBackClick: () -> Unit = {},
    onSave: (BusinessLocation) -> Unit = {},   // simpan ke DataStore / Room / API
    initialEditing: Boolean = false,
) {
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    var current by remember(savedLocation) { mutableStateOf(savedLocation) }
    var draft by remember { mutableStateOf(savedLocation) }
    // Belum ada lokasi tersimpan -> langsung mode edit.
    var isEditing by rememberSaveable { mutableStateOf(initialEditing || savedLocation == null) }

    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<BusinessLocation>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var reverseLoading by remember { mutableStateOf(false) }
    var reverseError by remember { mutableStateOf(false) }

    var centerPoint by remember {
        mutableStateOf(savedLocation?.let { GeoPoint(it.latitude, it.longitude) } ?: DefaultCenter)
    }
    var zoom by remember { mutableStateOf(if (savedLocation != null) ZoomPicked else ZoomDefault) }
    var recenterToken by remember { mutableIntStateOf(0) }

    var searchJob by remember { mutableStateOf<Job?>(null) }
    var reverseJob by remember { mutableStateOf<Job?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    var dbAddressId by remember { mutableStateOf<Int?>(null) }

    fun recenter(point: GeoPoint, newZoom: Double) {
        centerPoint = point
        zoom = newZoom
        recenterToken++
    }

    // Otomatis muat lokasi bisnis dari database saat halaman dibuka
    LaunchedEffect(Unit) {
        val currentUserId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
        val result = withContext(Dispatchers.IO) {
            runCatching {
                com.example.bpp_laundry.data.remote.RetrofitClient.instance.getBusinessAddress(userId = currentUserId)
            }
        }
        result.onSuccess { res ->
            if (res.isSuccessful && !res.body()?.data.isNullOrEmpty()) {
                val item = res.body()!!.data!!.first()
                dbAddressId = item.id
                val lat = item.latitude?.toDoubleOrNull()
                val lon = item.longitude?.toDoubleOrNull()
                if (lat != null && lon != null) {
                    val loc = BusinessLocation(
                        latitude = lat,
                        longitude = lon,
                        address = item.address ?: "",
                    )
                    current = loc
                    draft = loc
                    isEditing = false
                    recenter(GeoPoint(lat, lon), ZoomPicked)
                }
            }
        }
    }

    val shown = if (isEditing) draft else current

    fun pick(point: GeoPoint, known: BusinessLocation? = null, moveCamera: Boolean = false) {
        reverseJob?.cancel()
        reverseError = false
        if (moveCamera) recenter(point, ZoomPicked)

        if (known != null) {
            reverseLoading = false
            draft = known
            return
        }

        draft = BusinessLocation(point.latitude, point.longitude, address = "")
        reverseJob = scope.launch {
            reverseLoading = true
            val result = runCatching { Nominatim.reverse(point.latitude, point.longitude) }
            reverseLoading = false
            result
                .onSuccess { found -> found?.let { draft = it } ?: run { reverseError = true } }
                .onFailure { reverseError = true }
        }
    }

    fun runSearch() {
        val q = query.trim()
        if (q.length < 3) {
            searchError = "Masukkan minimal 3 karakter"
            return
        }
        focusManager.clearFocus()
        searchJob?.cancel()
        searchJob = scope.launch {
            searching = true
            searchError = null
            results = emptyList()
            val result = runCatching { Nominatim.search(q) }
            searching = false
            result
                .onSuccess {
                    results = it
                    if (it.isEmpty()) searchError = "Lokasi tidak ditemukan"
                }
                .onFailure { searchError = "Gagal mencari lokasi. Periksa koneksi internet." }
        }
    }

    fun startEdit() {
        draft = current
        reverseError = false
        isEditing = true
        current?.let { recenter(GeoPoint(it.latitude, it.longitude), ZoomPicked) }
    }

    fun cancelEdit() {
        searchJob?.cancel()
        reverseJob?.cancel()
        reverseLoading = false
        reverseError = false
        results = emptyList()
        searchError = null
        query = ""
        draft = current
        if (current == null) {
            onBackClick()
        } else {
            isEditing = false
            current?.let { recenter(GeoPoint(it.latitude, it.longitude), ZoomPicked) }
        }
    }

    fun save() {
        val value = draft ?: return
        isSaving = true
        scope.launch {
            val api = com.example.bpp_laundry.data.remote.RetrofitClient.instance
            val latStr = String.format(Locale.US, "%.8f", value.latitude)
            val lonStr = String.format(Locale.US, "%.8f", value.longitude)
            val currentId = dbAddressId

            val currentUserId = com.example.bpp_laundry.security.KeystoreTokenManager.getCurrentUserId()
            val saveResult = withContext(Dispatchers.IO) {
                runCatching {
                    if (currentId != null) {
                        api.updateBusinessAddress(
                            id = currentId,
                            request = com.example.bpp_laundry.data.model.UpdateBusinessAddressRequest(
                                id = currentId,
                                userId = currentUserId,
                                address = value.address,
                                latitude = latStr,
                                longitude = lonStr
                            )
                        )
                    } else {
                        api.createBusinessAddress(
                            request = com.example.bpp_laundry.data.model.CreateBusinessAddressRequest(
                                userId = currentUserId,
                                address = value.address,
                                latitude = latStr,
                                longitude = lonStr
                            )
                        )
                    }
                }
            }

            isSaving = false
            saveResult.onSuccess { response ->
                if (response.isSuccessful) {
                    val savedItem = response.body()?.data
                    if (savedItem != null) {
                        dbAddressId = savedItem.id
                    }
                    current = value
                    onSave(value)
                    results = emptyList()
                    query = ""
                    isEditing = false
                } else {
                    searchError = "Gagal menyimpan ke database (${response.code()})"
                }
            }.onFailure {
                // Tetap simpan ke state lokal jika offline atau terjadi error koneksi
                current = value
                onSave(value)
                results = emptyList()
                query = ""
                isEditing = false
            }
        }
    }

    AppMainLayout(
        horizontalPadding = 20.dp,
        verticalPadding = 16.dp,
        contentGap = 20.dp,
        topBar = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BackButton(onClick = onBackClick)
                Text(
                    text = "Lokasi Usaha",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        color = SettingsColors.Text,
                    ),
                )
            }
        },
        content = {
            if (isEditing) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SearchField(
                        value = query,
                        onValueChange = {
                            query = it
                            searchError = null
                        },
                        onSearch = ::runSearch,
                        onClear = {
                            query = ""
                            results = emptyList()
                            searchError = null
                        },
                    )
                    when {
                        searching -> HelperText("Mencari lokasi…")
                        searchError != null -> HelperText(searchError!!, SettingsColors.Danger)
                    }
                    if (results.isNotEmpty()) {
                        SearchResultList(
                            items = results,
                            onClick = { item ->
                                results = emptyList()
                                pick(
                                    point = GeoPoint(item.latitude, item.longitude),
                                    known = item,
                                    moveCamera = true,
                                )
                            },
                        )
                    }
                }
            }

            MapCard(
                marker = shown?.let { GeoPoint(it.latitude, it.longitude) },
                center = centerPoint,
                zoom = zoom,
                recenterToken = recenterToken,
                pickEnabled = isEditing,
                onPick = { pick(it) },
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionLabel(if (isEditing) "LOKASI TERPILIH" else "LOKASI USAHA")
                AddressCard(
                    location = shown,
                    loading = reverseLoading,
                    error = reverseError,
                    editing = isEditing,
                )
            }

            if (isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ActionButton(
                        text = "Batal",
                        primary = false,
                        onClick = ::cancelEdit,
                        modifier = Modifier.weight(1f),
                    )
                    ActionButton(
                        text = if (isSaving) "Menyimpan…" else "Simpan",
                        icon = Icons.Outlined.Save,
                        primary = true,
                        enabled = draft?.address?.isNotBlank() == true && !reverseLoading && !isSaving,
                        onClick = ::save,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                ActionButton(
                    text = "Edit Lokasi",
                    icon = Icons.Outlined.Edit,
                    primary = true,
                    onClick = ::startEdit,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        bottomBarHeight = 0.dp,
    )
}

/* -------------------------------------------------------------------------- */
/*  Peta (osmdroid + tile MapTiler)                                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun MapCard(
    marker: GeoPoint?,
    center: GeoPoint,
    zoom: Double,
    recenterToken: Int,
    pickEnabled: Boolean,
    onPick: (GeoPoint) -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MapHeight)
            .clip(CardShape)
            .background(SettingsColors.PrimaryTint)
            .border(1.dp, SettingsColors.Border, CardShape),
    ) {
        if (LocalInspectionMode.current) {
            // Preview Android Studio tidak bisa merender MapView.
            Text(
                text = "Peta",
                modifier = Modifier.align(Alignment.Center),
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 14.sp,
                    color = SettingsColors.Primary,
                ),
            )
        } else {
            OsmMapView(
                markerPoint = marker,
                centerPoint = center,
                zoom = zoom,
                recenterToken = recenterToken,
                pickEnabled = pickEnabled,
                onPick = onPick,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (pickEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(12.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(SettingsColors.Surface.copy(alpha = 0.92f))
                    .border(1.dp, SettingsColors.Border, RoundedCornerShape(999.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(
                    text = "Ketuk peta untuk memilih titik",
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = SettingsColors.Muted,
                    ),
                )
            }
        }

        // Atribusi wajib MapTiler + OpenStreetMap.
        Text(
            text = "© MapTiler © OpenStreetMap contributors",
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(SettingsColors.Surface.copy(alpha = 0.85f))
                .padding(horizontal = 6.dp, vertical = 2.dp),
            style = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Normal,
                fontSize = 10.sp,
                color = SettingsColors.Muted,
            ),
        )
    }
}

@Composable
private fun OsmMapView(
    markerPoint: GeoPoint?,
    centerPoint: GeoPoint,
    zoom: Double,
    recenterToken: Int,
    pickEnabled: Boolean,
    onPick: (GeoPoint) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnPick by rememberUpdatedState(onPick)
    val currentPickEnabled by rememberUpdatedState(pickEnabled)

    val mapView = remember {
        // Urutan sama seperti MainActivity: load config -> set user agent -> buat MapView.
        configureOsm(context)
        MapView(context).apply {
            setTileSource(MapTilerSource)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            minZoomLevel = 11.0
            maxZoomLevel = 19.0
            // Kunci scroll area agar fokus di seputar Makassar
            setScrollableAreaLimitDouble(MakassarBoundingBox)
            controller.setZoom(zoom)
            controller.setCenter(centerPoint)

            // Peta berada di dalam layout yang bisa di-scroll: jangan biarkan parent
            // merebut gesture geser/zoom peta.
            setOnTouchListener { v, event ->
                when (event.action) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }

            overlays.add(
                0,
                MapEventsOverlay(
                    object : MapEventsReceiver {
                        override fun singleTapConfirmedHelper(p: GeoPoint?): Boolean {
                            if (p == null || !currentPickEnabled) return false
                            currentOnPick(p)
                            return true
                        }

                        override fun longPressHelper(p: GeoPoint?): Boolean = false
                    },
                ),
            )
        }
    }

    val modernPinIcon = remember(context) {
        androidx.core.content.ContextCompat.getDrawable(context, R.drawable.ic_modern_marker)
    }

    val marker = remember {
        Marker(mapView).apply {
            modernPinIcon?.let { icon = it }
            // Ujung lancip pin berada di (0.5f horizontal, ~0.92f vertical sebelum bayangan)
            setAnchor(0.5f, 0.92f)
            setInfoWindow(null)
            isEnabled = false
            mapView.overlays.add(this)
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    LaunchedEffect(recenterToken) {
        mapView.controller.animateTo(centerPoint, zoom, 600L)
    }

    AndroidView(
        modifier = modifier,
        factory = { mapView },
        update = {
            if (markerPoint != null) {
                marker.position = markerPoint
                marker.isEnabled = true
            } else {
                marker.isEnabled = false
            }
            it.invalidate()
        },
    )
}

private fun configureOsm(context: Context) {
    val osm = Configuration.getInstance()
    osm.load(context, context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE))
    osm.userAgentValue = AppUserAgent
    val base = File(context.cacheDir, "osmdroid").apply { mkdirs() }
    osm.osmdroidBasePath = base
    osm.osmdroidTileCache = File(base, "tiles").apply { mkdirs() }
}

/* -------------------------------------------------------------------------- */
/*  Pencarian                                                                 */
/*  Field: tinggi 48, radius 12, border 1dp #DDE7E6                           */
/* -------------------------------------------------------------------------- */

@Composable
private fun SearchField(
    value: String,
    onValueChange: (String) -> Unit,
    onSearch: () -> Unit,
    onClear: () -> Unit,
) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(shape)
            .background(SettingsColors.Surface)
            .border(1.dp, SettingsColors.Border, shape)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = Icons.Outlined.Search,
            contentDescription = "Cari",
            tint = SettingsColors.Primary,
            modifier = Modifier
                .size(20.dp)
                .clickable(role = Role.Button, onClick = onSearch),
        )

        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            singleLine = true,
            textStyle = TextStyle(
                fontFamily = Inter,
                fontWeight = FontWeight.Normal,
                fontSize = 14.sp,
                color = SettingsColors.Text,
            ),
            cursorBrush = SolidColor(SettingsColors.Primary),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSearch() }),
            decorationBox = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) {
                        Text(
                            text = "Cari alamat atau nama tempat",
                            style = TextStyle(
                                fontFamily = Inter,
                                fontWeight = FontWeight.Normal,
                                fontSize = 14.sp,
                                color = SettingsColors.Muted,
                            ),
                        )
                    }
                    inner()
                }
            },
        )

        if (value.isNotEmpty()) {
            Icon(
                imageVector = Icons.Outlined.Close,
                contentDescription = "Hapus",
                tint = SettingsColors.Muted,
                modifier = Modifier
                    .size(18.dp)
                    .clickable(role = Role.Button, onClick = onClear),
            )
        }
    }
}

@Composable
private fun SearchResultList(
    items: List<BusinessLocation>,
    onClick: (BusinessLocation) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SettingsColors.Surface)
            .border(1.dp, SettingsColors.Border, CardShape),
    ) {
        items.forEachIndexed { index, item ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(role = Role.Button) { onClick(item) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = SettingsColors.Primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = item.address,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                    style = TextStyle(
                        fontFamily = Inter,
                        fontWeight = FontWeight.Normal,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        color = SettingsColors.Text,
                    ),
                )
            }
            if (index != items.lastIndex) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SettingsColors.Border),
                )
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Kartu alamat                                                              */
/* -------------------------------------------------------------------------- */

@Composable
private fun AddressCard(
    location: BusinessLocation?,
    loading: Boolean,
    error: Boolean,
    editing: Boolean,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CardShape)
            .background(SettingsColors.Surface)
            .border(1.dp, SettingsColors.Border, CardShape),
    ) {
        // Header: ikon + alamat lengkap
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(SettingsColors.PrimaryTint),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Place,
                    contentDescription = null,
                    tint = SettingsColors.Primary,
                    modifier = Modifier.size(20.dp),
                )
            }

            val (text, color) = when {
                loading -> "Mengambil alamat…" to SettingsColors.Muted
                error -> "Alamat tidak ditemukan. Ketuk titik lain pada peta." to SettingsColors.Danger
                location == null -> "Belum ada titik dipilih. Cari lokasi atau ketuk peta." to SettingsColors.Muted
                location.address.isBlank() -> "Mengambil alamat…" to SettingsColors.Muted
                else -> location.address to SettingsColors.Text
            }
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = if (color == SettingsColors.Text) FontWeight.SemiBold else FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = color,
                ),
            )
        }

        if (location != null) {
            val rows = listOf(
                "Kelurahan/Desa" to location.village,
                "Kecamatan" to location.district,
                "Kota/Kabupaten" to location.city,
                "Provinsi" to location.province,
                "Kode pos" to location.postalCode,
                "Koordinat" to String.format(
                    Locale.US, "%.6f, %.6f", location.latitude, location.longitude,
                ),
            ).filter { it.second.isNotBlank() }

            rows.forEach { (label, value) ->
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(SettingsColors.Border),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.weight(0.4f),
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.Normal,
                            fontSize = 12.sp,
                            color = SettingsColors.Muted,
                        ),
                    )
                    Text(
                        text = value,
                        modifier = Modifier.weight(0.6f),
                        style = TextStyle(
                            fontFamily = Inter,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            color = SettingsColors.Text,
                        ),
                    )
                }
            }
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Komponen kecil                                                            */
/* -------------------------------------------------------------------------- */

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = TextStyle(
            fontFamily = Inter,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 0.6.sp,
            color = SettingsColors.Muted,
        ),
    )
}

@Composable
private fun HelperText(text: String, color: Color = SettingsColors.Muted) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = 4.dp),
        style = TextStyle(
            fontFamily = Inter,
            fontWeight = FontWeight.Normal,
            fontSize = 12.sp,
            color = color,
        ),
    )
}

/** Tombol: tinggi 48, radius 12, Medium 16. Sekunder: border 1,5dp. */
@Composable
private fun ActionButton(
    text: String,
    primary: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(12.dp)
    val contentColor = if (primary) SettingsColors.OnPrimary else SettingsColors.Primary
    val container = if (primary) {
        if (enabled) SettingsColors.Primary else SettingsColors.Primary.copy(alpha = 0.4f)
    } else {
        SettingsColors.Surface
    }

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(container)
            .then(
                if (primary) Modifier else Modifier.border(1.5.dp, SettingsColors.Primary, shape),
            )
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = text,
                maxLines = 1,
                style = TextStyle(
                    fontFamily = Inter,
                    fontWeight = FontWeight.Medium,
                    fontSize = 16.sp,
                    color = contentColor,
                ),
            )
        }
    }
}

/* -------------------------------------------------------------------------- */
/*  Preview                                                                   */
/* -------------------------------------------------------------------------- */

private val previewLocation = BusinessLocation(
    latitude = -5.1477,
    longitude = 119.4327,
    address = "Jl. Pengayoman, Panakkukang, Kota Makassar, Sulawesi Selatan, 90231",
    village = "Masale",
    district = "Panakkukang",
    city = "Kota Makassar",
    province = "Sulawesi Selatan",
    postalCode = "90231",
)

@Preview(name = "Lokasi tersimpan", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun BusinessLocationViewPreview() =
    BusinessLocationScreen(savedLocation = previewLocation)

@Preview(name = "Mode edit", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun BusinessLocationEditPreview() =
    BusinessLocationScreen(savedLocation = previewLocation, initialEditing = true)

@Preview(name = "Belum ada lokasi", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun BusinessLocationEmptyPreview() = BusinessLocationScreen()