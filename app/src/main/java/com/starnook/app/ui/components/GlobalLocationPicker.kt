package com.starnook.app.ui.components

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.starnook.app.R
import com.starnook.app.data.location.GlobalLocations
import com.starnook.app.ui.theme.BrandEmerald
import kotlinx.coroutines.launch

/**
 * Worldwide Country -> City picker with 1-tap GPS auto-detection and custom city entry.
 * Works globally across 30+ major countries and any custom city on Earth.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GlobalLocationPicker(
    country: String,
    city: String,
    onLocationChanged: (country: String, city: String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showCountryDialog by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }
    var gpsStatusMessage by remember { mutableStateOf<String?>(null) }

    val resolvedCountry = remember(country, city) {
        if (country.isNotBlank()) {
            GlobalLocations.countries.firstOrNull { it.name.equals(country, ignoreCase = true) }
        } else {
            GlobalLocations.findCountryForCity(city)
        }
    }
    val displayCountry = country.ifBlank { resolvedCountry?.name.orEmpty() }
    val gpsUnavailableText = stringResource(R.string.location_gps_unavailable)

    fun runGpsDetection() {
        isDetectingGps = true
        gpsStatusMessage = null
        scope.launch {
            val detected = GlobalLocations.detectCurrentCountryAndCity(context)
            isDetectingGps = false
            if (detected != null) {
                onLocationChanged(detected.country, detected.city)
            } else {
                gpsStatusMessage = gpsUnavailableText
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants.values.any { it }
        if (granted) {
            runGpsDetection()
        } else {
            gpsStatusMessage = gpsUnavailableText
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedButton(
            onClick = {
                if (GlobalLocations.hasLocationPermission(context)) {
                    runGpsDetection()
                } else {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                            Manifest.permission.ACCESS_FINE_LOCATION,
                        ),
                    )
                }
            },
            enabled = !isDetectingGps,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (isDetectingGps) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.location_detecting_gps))
            } else {
                Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = BrandEmerald, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.location_use_gps_btn))
            }
        }

        if (gpsStatusMessage != null) {
            Text(
                text = gpsStatusMessage.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }

        // Country selector button
        OutlinedButton(
            onClick = { showCountryDialog = true },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (displayCountry.isNotBlank()) {
                    stringResource(R.string.location_country_selected, displayCountry)
                } else {
                    stringResource(R.string.location_select_country)
                },
            )
        }

        // Suggested cities for chosen country
        val suggestedCities = resolvedCountry?.cities.orEmpty()
        if (suggestedCities.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                suggestedCities.forEach { suggested ->
                    FilterChip(
                        selected = city.equals(suggested, ignoreCase = true),
                        onClick = { onLocationChanged(displayCountry, suggested) },
                        label = { Text(suggested) },
                    )
                }
            }
        }

        // Direct city input (supports any city on Earth)
        OutlinedTextField(
            value = city,
            onValueChange = { onLocationChanged(displayCountry, it) },
            label = { Text(stringResource(R.string.location_city_input_label)) },
            placeholder = { Text(stringResource(R.string.location_city_input_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }

    if (showCountryDialog) {
        var search by remember { mutableStateOf("") }
        val filtered = remember(search) {
            val q = search.trim()
            if (q.isEmpty()) {
                GlobalLocations.countries
            } else {
                GlobalLocations.countries.filter {
                    it.name.contains(q, ignoreCase = true) ||
                        it.code.equals(q, ignoreCase = true) ||
                        it.cities.any { c -> c.contains(q, ignoreCase = true) }
                }
            }
        }
        AlertDialog(
            onDismissRequest = { showCountryDialog = false },
            title = { Text(stringResource(R.string.location_select_country)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text(stringResource(R.string.location_search_country_hint)) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                        items(filtered, key = { it.code }) { item ->
                            TextButton(
                                onClick = {
                                    val nextCity = item.cities.firstOrNull().orEmpty()
                                    onLocationChanged(item.name, nextCity)
                                    showCountryDialog = false
                                },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(item.name)
                                    Text(
                                        text = item.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        if (search.isNotBlank() && filtered.isEmpty()) {
                            item {
                                Spacer(Modifier.height(4.dp))
                                TextButton(
                                    onClick = {
                                        onLocationChanged(search.trim(), city)
                                        showCountryDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(stringResource(R.string.location_use_custom_country, search.trim()))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showCountryDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }
}
