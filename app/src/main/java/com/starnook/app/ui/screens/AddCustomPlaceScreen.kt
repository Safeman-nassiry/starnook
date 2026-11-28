package com.starnook.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.EditLocationAlt
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.starnook.app.R
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.Place
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier
import com.starnook.app.domain.model.ThemeMode
import com.starnook.app.ui.i18n.localizedLabel
import com.starnook.app.ui.i18n.localizedName
import com.starnook.app.ui.location.LocationHelper
import com.starnook.app.ui.location.rememberLifecycleAwareMapView
import com.starnook.app.ui.theme.BrandBrunswick
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import java.io.File
import java.util.Locale
import java.util.UUID

private enum class PinOrigin(val labelRes: Int) {
    CITY_DEFAULT(R.string.pin_origin_city),
    MAP_PIN(R.string.pin_origin_map),
    GPS_LIVE(R.string.pin_origin_gps),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomPlaceScreen(
    defaultCity: String,
    themeMode: ThemeMode,
    existingPlace: Place? = null,
    onBack: () -> Unit,
    onImportPhoto: suspend (Uri) -> String?,
    onSavePlace: (
        name: String,
        categories: List<PlaceCategory>,
        city: String,
        neighborhood: String,
        address: String?,
        priceTier: PriceTier,
        cuisines: List<String>,
        description: String,
        latitude: Double,
        longitude: Double,
        photoPaths: List<String>,
    ) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val initialPreset = remember(existingPlace, defaultCity) {
        val targetCity = existingPlace?.city ?: defaultCity
        SeedDataLoader.moroccoCities.firstOrNull { it.name.equals(targetCity, ignoreCase = true) }
            ?: SeedDataLoader.moroccoCities.first()
    }

    var name by remember(existingPlace?.id) { mutableStateOf(existingPlace?.name ?: "") }
    var selectedCategories by remember(existingPlace?.id) {
        mutableStateOf(existingPlace?.allCategories()?.toSet() ?: setOf(PlaceCategory.CAFE))
    }
    var city by remember(existingPlace?.id) { mutableStateOf(existingPlace?.city ?: defaultCity) }
    var neighborhood by remember(existingPlace?.id) { mutableStateOf(existingPlace?.neighborhood ?: "") }
    var address by remember(existingPlace?.id) { mutableStateOf(existingPlace?.address ?: "") }
    var priceTier by remember(existingPlace?.id) { mutableStateOf(existingPlace?.priceTier ?: PriceTier.MODERATE) }
    var cuisinesText by remember(existingPlace?.id) {
        mutableStateOf(existingPlace?.cuisines?.joinToString(", ") ?: "")
    }
    var description by remember(existingPlace?.id) { mutableStateOf(existingPlace?.description ?: "") }
    var photoPaths by remember(existingPlace?.id) { mutableStateOf(existingPlace?.photoPaths ?: emptyList()) }
    var nameError by remember { mutableStateOf(false) }

    var latitude by remember(existingPlace?.id) {
        mutableDoubleStateOf(existingPlace?.latitude ?: initialPreset.latitude)
    }
    var longitude by remember(existingPlace?.id) {
        mutableDoubleStateOf(existingPlace?.longitude ?: initialPreset.longitude)
    }
    var pinOrigin by remember(existingPlace?.id) {
        mutableStateOf(if (existingPlace != null) PinOrigin.MAP_PIN else PinOrigin.CITY_DEFAULT)
    }
    var locatingGps by remember { mutableStateOf(false) }
    var locationHint by remember { mutableStateOf<String?>(null) }
    var showMapPicker by remember { mutableStateOf(false) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val isDarkTheme = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 5),
    ) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val imported = uris.mapNotNull { onImportPhoto(it) }
                if (imported.isNotEmpty()) {
                    photoPaths = (photoPaths + imported).distinct().take(5)
                }
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            scope.launch {
                val imported = onImportPhoto(uri)
                if (imported != null) {
                    photoPaths = (photoPaths + imported).distinct().take(5)
                }
            }
        }
    }

    fun launchCamera() {
        val dir = File(context.cacheDir, "camera").apply { if (!exists()) mkdirs() }
        val file = File(dir, "capture-${UUID.randomUUID()}.jpg")
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    fun requestCurrentGpsPin() {
        locatingGps = true
        locationHint = null
        LocationHelper.fetchCachedOrLiveLocation(
            context = context,
            onCached = { loc ->
                latitude = loc.latitude
                longitude = loc.longitude
                pinOrigin = PinOrigin.GPS_LIVE
            },
            onLive = { loc ->
                locatingGps = false
                latitude = loc.latitude
                longitude = loc.longitude
                pinOrigin = PinOrigin.GPS_LIVE
                locationHint = "Location updated from your live GPS."
            },
            onGpsDisabled = {
                locatingGps = false
                locationHint = "Turn on device GPS to capture exact coordinates."
            },
            onTimeout = {
                locatingGps = false
                if (pinOrigin != PinOrigin.GPS_LIVE) {
                    locationHint = "Could not lock GPS signal yet — try picking on the map."
                }
            },
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            requestCurrentGpsPin()
        } else {
            locationHint = "Location permission denied — use 'Pick on Map' to drop the pin."
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.action_back))
            }
            Text(
                text = if (existingPlace == null) stringResource(R.string.add_place_title) else stringResource(R.string.edit_place_title),
                style = MaterialTheme.typography.titleLarge,
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.place_photos_count, photoPaths.size), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.place_photos_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { launchCamera() },
                        enabled = photoPaths.size < 5,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.camera_label))
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        enabled = photoPaths.size < 5,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.gallery_label))
                    }
                }
            }

            if (photoPaths.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(photoPaths) { path ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.size(96.dp),
                        ) {
                            Box {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = stringResource(R.string.cd_place_photo),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                IconButton(
                                    onClick = { photoPaths = photoPaths - path },
                                    modifier = Modifier.align(Alignment.TopEnd),
                                ) {
                                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_remove_photo))
                                }
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError && it.isNotBlank()) nameError = false
                },
                label = { Text(stringResource(R.string.place_name_label)) },
                isError = nameError,
                supportingText = if (nameError) { { Text(stringResource(R.string.place_name_error)) } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(stringResource(R.string.place_types_label), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(R.string.place_types_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaceCategory.entries.forEach { cat ->
                    val isSelected = cat in selectedCategories
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            selectedCategories = if (isSelected && selectedCategories.size > 1) {
                                selectedCategories - cat
                            } else {
                                selectedCategories + cat
                            }
                        },
                        label = { Text(cat.localizedName()) },
                    )
                }
            }

            Text(stringResource(R.string.city_label), style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeedDataLoader.moroccoCities.forEach { preset ->
                    FilterChip(
                        selected = city.equals(preset.name, ignoreCase = true),
                        onClick = {
                            city = preset.name
                            if (pinOrigin == PinOrigin.CITY_DEFAULT) {
                                latitude = preset.latitude
                                longitude = preset.longitude
                            }
                        },
                        label = { Text(preset.name) },
                    )
                }
            }
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(stringResource(R.string.add_place_other_city)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            // Exact Location Pin Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.exact_map_pin_label), style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${stringResource(pinOrigin.labelRes)} · ${
                                    String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
                                }",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (pinOrigin == PinOrigin.CITY_DEFAULT) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    BrandBrunswick
                                },
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (pinOrigin == PinOrigin.CITY_DEFAULT) {
                                MaterialTheme.colorScheme.surface
                            } else {
                                BrandEmerald.copy(alpha = 0.22f)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (pinOrigin == PinOrigin.CITY_DEFAULT) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    BrandEmerald
                                },
                                modifier = Modifier.padding(8.dp),
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { showMapPicker = true },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Icon(Icons.Outlined.EditLocationAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.pick_on_map))
                        }
                        OutlinedButton(
                            onClick = {
                                if (LocationHelper.hasAnyLocationPermission(context)) {
                                    if (!LocationHelper.isDeviceLocationEnabled(context)) {
                                        locationHint = context.getString(R.string.add_place_gps_off)
                                        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                                    } else {
                                        requestCurrentGpsPin()
                                    }
                                } else {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION,
                                        ),
                                    )
                                }
                            },
                            enabled = !locatingGps,
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            if (locatingGps) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Outlined.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (locatingGps) stringResource(R.string.locating_label) else stringResource(R.string.use_my_gps))
                        }
                    }

                    if (locationHint != null) {
                        Text(
                            text = locationHint.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            OutlinedTextField(
                value = neighborhood,
                onValueChange = { neighborhood = it },
                label = { Text(stringResource(R.string.add_place_neighborhood)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text(stringResource(R.string.add_place_street)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text(stringResource(R.string.add_place_price_range), style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriceTier.entries.forEach { tier ->
                    FilterChip(
                        selected = priceTier == tier,
                        onClick = { priceTier = tier },
                        label = { Text("${tier.symbol} ${tier.localizedLabel()}") },
                    )
                }
            }

            OutlinedTextField(
                value = cuisinesText,
                onValueChange = { cuisinesText = it },
                label = { Text(stringResource(R.string.add_place_cuisines)) },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text(stringResource(R.string.add_place_note)) },
                minLines = 2,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
        }

        Button(
            onClick = {
                if (name.isBlank()) {
                    nameError = true
                    return@Button
                }
                onSavePlace(
                    name.trim(),
                    selectedCategories.toList(),
                    city.trim().ifEmpty { "Rabat" },
                    neighborhood.trim(),
                    address.trim().takeIf { it.isNotEmpty() },
                    priceTier,
                    cuisinesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    description.trim(),
                    latitude,
                    longitude,
                    photoPaths,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text(if (existingPlace == null) stringResource(R.string.save_place) else stringResource(R.string.save_changes))
        }
    }

    if (showMapPicker) {
        MapPinPickerDialog(
            initialLatLng = LatLng(latitude, longitude),
            darkTheme = isDarkTheme,
            onConfirm = { picked ->
                latitude = picked.latitude
                longitude = picked.longitude
                pinOrigin = PinOrigin.MAP_PIN
                locationHint = context.getString(R.string.add_place_pin_set)
                showMapPicker = false
            },
            onDismiss = { showMapPicker = false },
        )
    }
}

@Composable
private fun MapPinPickerDialog(
    initialLatLng: LatLng,
    darkTheme: Boolean,
    onConfirm: (LatLng) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val mapView = rememberLifecycleAwareMapView(context)
    var pinLatLng by remember { mutableStateOf(initialLatLng) }
    var mapInstance by remember { mutableStateOf<MapLibreMap?>(null) }
    var mapFailed by remember { mutableStateOf(false) }

    val styleUrl = LocationHelper.openFreeMapStyleUrl(darkTheme)

    LaunchedEffect(styleUrl) {
        mapFailed = false
        mapView.addOnDidFailLoadingMapListener { mapFailed = true }
        mapView.getMapAsync { map ->
            mapInstance = map
            map.uiSettings.isLogoEnabled = false
            map.uiSettings.isAttributionEnabled = false
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(initialLatLng, 15.2))
            map.setStyle(Style.Builder().fromUri(styleUrl))
            map.addOnCameraMoveListener {
                map.cameraPosition.target?.let { target ->
                    pinLatLng = target
                }
            }
            map.addOnMapClickListener { clicked ->
                pinLatLng = clicked
                map.animateCamera(CameraUpdateFactory.newLatLng(clicked))
                true
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                if (mapFailed) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.add_place_map_offline),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                } else {
                    AndroidView(
                        factory = { mapView },
                        modifier = Modifier.fillMaxSize(),
                    )

                    // Center crosshair pin indicating exact drop coordinate
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .offset(y = (-18).dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(14.dp)
                                .offset(y = 20.dp)
                                .background(BrandBrunswick.copy(alpha = 0.25f), CircleShape),
                        )
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = stringResource(R.string.cd_selected_pin),
                            tint = BrandEmerald,
                            modifier = Modifier.size(44.dp),
                        )
                    }
                }

                // Top header overlay
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close_map_picker))
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.move_map_pin_hint),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            )
                            Text(
                                text = String.format(Locale.US, "%.5f, %.5f", pinLatLng.latitude, pinLatLng.longitude),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { onConfirm(pinLatLng) }) {
                            Text(stringResource(R.string.confirm_label))
                        }
                    }
                }

                // Bottom GPS snap + Confirm button
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                if (LocationHelper.hasAnyLocationPermission(context)) {
                                    LocationHelper.fetchCachedOrLiveLocation(
                                        context = context,
                                        onCached = { loc ->
                                            val latLng = LatLng(loc.latitude, loc.longitude)
                                            pinLatLng = latLng
                                            mapInstance?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16.0))
                                        },
                                        onLive = { loc ->
                                            val latLng = LatLng(loc.latitude, loc.longitude)
                                            pinLatLng = latLng
                                            mapInstance?.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16.0))
                                        },
                                    )
                                }
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                        ) {
                            Icon(Icons.Outlined.MyLocation, contentDescription = stringResource(R.string.cd_snap_gps))
                        }
                    }

                    Button(
                        onClick = { onConfirm(pinLatLng) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.confirm_pin_location))
                    }
                }
            }
        }
    }
}
