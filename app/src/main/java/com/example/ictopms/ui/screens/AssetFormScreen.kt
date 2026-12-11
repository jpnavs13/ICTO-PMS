package com.example.ictopms.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ictopms.data.model.Asset
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssetFormScreen(
    existingAsset: Asset?,
    prefillData: String?,
    onSave: (Asset) -> Unit,
    onBack: () -> Unit,
    isLoading: Boolean
) {
    val scrollState = rememberScrollState()

    var article by remember(existingAsset) { mutableStateOf(existingAsset?.article ?: "") }
    var brand by remember(existingAsset) { mutableStateOf(existingAsset?.brand ?: "") }
    var model by remember(existingAsset) { mutableStateOf(existingAsset?.model ?: "") }
    var serialNumber by remember(existingAsset) { mutableStateOf(existingAsset?.serialNumber ?: "") }
    var equipmentType by remember(existingAsset) { mutableStateOf(existingAsset?.equipmentType ?: "") }
    var office by remember(existingAsset) { mutableStateOf(existingAsset?.office ?: "ICTO") }
    var location by remember(existingAsset) { mutableStateOf(existingAsset?.location ?: "") }
    var endUser by remember(existingAsset) { mutableStateOf(existingAsset?.endUser ?: "") }
    var propertyNo by remember(existingAsset, prefillData) {
        mutableStateOf(existingAsset?.propertyNo ?: prefillData ?: "")
    }
    var cpu by remember(existingAsset) { mutableStateOf(existingAsset?.cpu ?: "") }
    var fundSource by remember(existingAsset) { mutableStateOf(existingAsset?.fundSource ?: "") }
    var unitCost by remember(existingAsset) {
        mutableStateOf(
            if (existingAsset != null && existingAsset.unitCost != 0.0) existingAsset.unitCost.toString() else ""
        )
    }
    var dateAcquired by remember(existingAsset) {
        mutableStateOf(
            if (existingAsset != null && existingAsset.dateAcquired > 0L) {
                SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(existingAsset.dateAcquired))
            } else {
                ""
            }
        )
    }

    val isEditing = existingAsset != null

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Edit Asset Detail" else "Register New Asset", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    titleContentColor = MaterialTheme.colorScheme.onPrimary,
                    navigationIconContentColor = MaterialTheme.colorScheme.onPrimary
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Header Decoration
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .background(
                        brush = Brush.verticalGradient(
                            colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.background)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp)
                    .offset(y = (-40).dp)
                    .verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                FormSection("Basic Information", Icons.Default.Inventory) {
                    CustomTextField(value = article, onValueChange = { article = it }, label = "Article / Item Name")
                    CustomTextField(value = equipmentType, onValueChange = { equipmentType = it }, label = "Equipment Type")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomTextField(value = brand, onValueChange = { brand = it }, label = "Brand", modifier = Modifier.weight(1f))
                        CustomTextField(value = model, onValueChange = { model = it }, label = "Model", modifier = Modifier.weight(1f))
                    }
                    CustomTextField(value = serialNumber, onValueChange = { serialNumber = it }, label = "Serial Number")
                    CustomTextField(value = cpu, onValueChange = { cpu = it }, label = "CPU / Processor Specs")
                }

                FormSection("Location & Assignment", Icons.Default.LocationOn) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CustomTextField(value = office, onValueChange = { office = it }, label = "Office", modifier = Modifier.weight(1f))
                        CustomTextField(value = location, onValueChange = { location = it }, label = "Specific Location", modifier = Modifier.weight(1f))
                    }
                    CustomTextField(value = endUser, onValueChange = { endUser = it }, label = "Accountable End-User")
                    CustomTextField(value = propertyNo, onValueChange = { propertyNo = it }, label = "Property Number", 
                        isHighlighted = prefillData != null && !isEditing)
                }

                FormSection("Acquisition Details", Icons.Default.Info) {
                    CustomTextField(value = fundSource, onValueChange = { fundSource = it }, label = "Source of Fund")
                    CustomTextField(
                        value = unitCost, 
                        onValueChange = { unitCost = it }, 
                        label = "Unit Cost (PHP)", 
                        keyboardType = KeyboardType.Decimal
                    )
                    CustomTextField(
                        value = dateAcquired,
                        onValueChange = { dateAcquired = it },
                        label = "Date Acquired (YYYY-MM-DD)"
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = {
                        val base = existingAsset ?: Asset()
                        val parsedDateAcquired = if (dateAcquired.isNotBlank()) {
                            try {
                                SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateAcquired.trim())?.time
                                    ?: base.dateAcquired
                            } catch (_: Exception) {
                                base.dateAcquired
                            }
                        } else {
                            0L
                        }
                        val asset = base.copy(
                            article = article.trim(),
                            brand = brand.trim(),
                            model = model.trim(),
                            serialNumber = serialNumber.trim(),
                            equipmentType = equipmentType.trim(),
                            office = office.trim().ifBlank { "ICTO" },
                            location = location.trim(),
                            endUser = endUser.trim(),
                            propertyNo = propertyNo.trim(),
                            cpu = cpu.trim(),
                            fundSource = fundSource.trim(),
                            unitCost = unitCost.toDoubleOrNull() ?: 0.0,
                            dateAcquired = parsedDateAcquired
                        )
                        onSave(asset)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    enabled = !isLoading && article.isNotBlank() && propertyNo.isNotBlank()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp), color = Color.White)
                    } else {
                        Text(if (isEditing) "UPDATE RECORD" else "SAVE ASSET RECORD", fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    }
                }
                
                Spacer(modifier = Modifier.height(40.dp))
            }
        }
    }
}

@Composable
fun FormSection(title: String, icon: ImageVector, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(16.dp))
            content()
        }
    }
}

@Composable
fun CustomTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    keyboardType: KeyboardType = KeyboardType.Text,
    isHighlighted: Boolean = false
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = if (isHighlighted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = if (isHighlighted) MaterialTheme.colorScheme.tertiary.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline
        )
    )
}
