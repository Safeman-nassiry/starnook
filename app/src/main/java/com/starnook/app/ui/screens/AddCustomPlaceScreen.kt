package com.starnook.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.starnook.app.data.seed.SeedDataLoader
import com.starnook.app.domain.model.PlaceCategory
import com.starnook.app.domain.model.PriceTier

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddCustomPlaceScreen(
    defaultCity: String,
    onBack: () -> Unit,
    onCreatePlace: (
        name: String,
        category: PlaceCategory,
        city: String,
        neighborhood: String,
        address: String?,
        priceTier: PriceTier,
        cuisines: List<String>,
        description: String,
        latitude: Double,
        longitude: Double,
    ) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PlaceCategory.CAFE) }
    var city by remember { mutableStateOf(defaultCity) }
    var neighborhood by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var priceTier by remember { mutableStateOf(PriceTier.MODERATE) }
    var cuisinesText by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var nameError by remember { mutableStateOf(false) }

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
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
            }
            Text("Add a Place", style = MaterialTheme.typography.titleLarge)
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    name = it
                    if (nameError && it.isNotBlank()) nameError = false
                },
                label = { Text("Place name *") },
                isError = nameError,
                supportingText = if (nameError) { { Text("Please enter a place name") } } else null,
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Category", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PlaceCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.displayName) },
                    )
                }
            }

            Text("City", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                SeedDataLoader.moroccoCities.forEach { preset ->
                    FilterChip(
                        selected = city.equals(preset.name, ignoreCase = true),
                        onClick = { city = preset.name },
                        label = { Text(preset.name) },
                    )
                }
            }
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("Or enter another city") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = neighborhood,
                onValueChange = { neighborhood = it },
                label = { Text("Neighborhood / Area") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = address,
                onValueChange = { address = it },
                label = { Text("Street address (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )

            Text("Price range", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PriceTier.entries.forEach { tier ->
                    FilterChip(
                        selected = priceTier == tier,
                        onClick = { priceTier = tier },
                        label = { Text("${tier.symbol} ${tier.label}") },
                    )
                }
            }

            OutlinedTextField(
                value = cuisinesText,
                onValueChange = { cuisinesText = it },
                label = { Text("Cuisines or specialties (comma-separated)") },
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Short note about this spot (optional)") },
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
                val preset = SeedDataLoader.moroccoCities.firstOrNull {
                    it.name.equals(city.trim(), ignoreCase = true)
                }
                onCreatePlace(
                    name.trim(),
                    selectedCategory,
                    city.trim().ifEmpty { "Casablanca" },
                    neighborhood.trim(),
                    address.trim().takeIf { it.isNotEmpty() },
                    priceTier,
                    cuisinesText.split(",").map { it.trim() }.filter { it.isNotEmpty() },
                    description.trim(),
                    preset?.latitude ?: 33.5731,
                    preset?.longitude ?: -7.5898,
                )
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
        ) {
            Text("Save Place")
        }
    }
}
