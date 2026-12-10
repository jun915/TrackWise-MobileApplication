package com.example.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BakeryDining
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Egg
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Kitchen
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.SetMeal
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.data.GroceryItemEntity
import com.example.ui.theme.BrandAmber
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandIndigo
import com.example.ui.theme.BrandOrange
import com.example.ui.theme.BrandRose
import com.example.ui.theme.BrandViolet
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class GroceryAisle(
    val id: String,
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val tint: Color,
    val legacyAliases: List<String>,
    val keywords: List<String>
) {
    PRODUCE(
        id = "Produce",
        label = "Produce",
        shortLabel = "Produce",
        icon = Icons.Rounded.Eco,
        tint = BrandGreen,
        legacyAliases = listOf("Produce", "Fruits", "Vegetables", "Fruits & Veg"),
        keywords = listOf(
            "apple", "banana", "orange", "mango", "grape", "berry", "berries", "lemon", "lime",
            "tomato", "potato", "onion", "garlic", "ginger", "carrot", "spinach", "lettuce",
            "cucumber", "pepper", "capsicum", "broccoli", "cauliflower", "cabbage", "coriander",
            "cilantro", "mint", "chili", "chilli", "avocado", "salad", "mushroom", "peas",
            "beans", "okra", "bhindi", "palak", "methi", "fruit", "veg", "vegetable", "produce"
        )
    ),
    DAIRY(
        id = "Dairy & Eggs",
        label = "Dairy & Eggs",
        shortLabel = "Dairy",
        icon = Icons.Rounded.Egg,
        tint = BrandCyan,
        legacyAliases = listOf("Dairy", "Dairy & Eggs"),
        keywords = listOf(
            "milk", "egg", "eggs", "cheese", "butter", "ghee", "yogurt", "yoghurt", "curd",
            "dahi", "paneer", "cream", "buttermilk", "lassi", "tofu", "almond milk", "oat milk"
        )
    ),
    BAKERY(
        id = "Bakery",
        label = "Bakery",
        shortLabel = "Bakery",
        icon = Icons.Rounded.BakeryDining,
        tint = BrandAmber,
        legacyAliases = listOf("Bakery", "Bread"),
        keywords = listOf(
            "bread", "bun", "buns", "bagel", "croissant", "cake", "pastry", "muffin", "pav",
            "roti", "naan", "tortilla", "wrap", "rusk", "toast", "biscuit", "cookie", "cookies"
        )
    ),
    PANTRY(
        id = "Pantry & Grains",
        label = "Pantry & Grains",
        shortLabel = "Pantry",
        icon = Icons.Rounded.Kitchen,
        tint = BrandOrange,
        legacyAliases = listOf("Pantry", "Pantry & Grains", "Staples", "Grains"),
        keywords = listOf(
            "rice", "atta", "flour", "wheat", "dal", "lentil", "lentils", "pasta", "noodle",
            "noodles", "oats", "cereal", "oil", "olive oil", "sugar", "salt", "spice", "masala",
            "turmeric", "cumin", "pepper", "sauce", "ketchup", "jam", "honey", "peanut butter",
            "nuts", "almond", "cashew", "walnut", "dates", "raisin", "chocolate", "chips", "snack",
            "vinegar", "soy sauce", "baking", "yeast", "poha", "suji", "besan", "chickpea", "chana"
        )
    ),
    MEAT(
        id = "Meat & Seafood",
        label = "Meat & Seafood",
        shortLabel = "Meat",
        icon = Icons.Rounded.SetMeal,
        tint = BrandRose,
        legacyAliases = listOf("Meat & Seafood", "Meat", "Seafood", "Protein"),
        keywords = listOf(
            "chicken", "mutton", "lamb", "beef", "fish", "salmon", "tuna", "prawn", "prawns",
            "shrimp", "keema", "mince", "steak", "sausage", "bacon", "turkey", "seafood", "meat"
        )
    ),
    BEVERAGES(
        id = "Beverages",
        label = "Beverages",
        shortLabel = "Drinks",
        icon = Icons.Rounded.LocalCafe,
        tint = BrandIndigo,
        legacyAliases = listOf("Beverages", "Drinks"),
        keywords = listOf(
            "water", "juice", "tea", "chai", "coffee", "soda", "cola", "drink", "coconut water",
            "sparkling", "lemonade", "energy drink", "green tea", "matcha", "cocoa", "smoothie"
        )
    ),
    HOUSEHOLD(
        id = "Household & Personal",
        label = "Household & Personal",
        shortLabel = "Home",
        icon = Icons.Rounded.CleaningServices,
        tint = BrandViolet,
        legacyAliases = listOf("Household & Personal", "Household", "Personal Care", "Cleaning"),
        keywords = listOf(
            "soap", "shampoo", "conditioner", "toothpaste", "toothbrush", "detergent", "surf",
            "dish", "dishwash", "tissue", "napkin", "paper towel", "toilet paper", "foil",
            "trash bag", "garbage bag", "cleaner", "bleach", "sanitizer", "lotion", "deodorant",
            "sponge", "mop", "battery", "batteries", "candle"
        )
    ),
    OTHER(
        id = "Other",
        label = "Other",
        shortLabel = "Other",
        icon = Icons.Rounded.Inventory2,
        tint = Color(0xFF64748B),
        legacyAliases = listOf("Other", "General", ""),
        keywords = emptyList()
    );

    companion object {
        fun fromCategory(raw: String?): GroceryAisle {
            val cleaned = raw?.trim().orEmpty()
            if (cleaned.isBlank()) return OTHER
            return entries.firstOrNull { aisle ->
                aisle.id.equals(cleaned, ignoreCase = true) ||
                    aisle.label.equals(cleaned, ignoreCase = true) ||
                    aisle.legacyAliases.any { it.equals(cleaned, ignoreCase = true) }
            } ?: OTHER
        }

        fun detectFromItemName(itemName: String): GroceryAisle {
            val lower = itemName.lowercase(Locale.ROOT)
            for (aisle in entries) {
                if (aisle == OTHER) continue
                if (aisle.keywords.any { kw ->
                        lower == kw ||
                            lower.startsWith("$kw ") ||
                            lower.endsWith(" $kw") ||
                            lower.contains(" $kw ") ||
                            (kw.length >= 4 && lower.contains(kw))
                    }
                ) {
                    return aisle
                }
            }
            return OTHER
        }
    }
}

data class GroceryUnitOption(
    val shortLabel: String,
    val priceUnitKey: String,
    val step: Double
)

val GroceryUnitPresets = listOf(
    GroceryUnitOption("pcs", "single item", 1.0),
    GroceryUnitOption("kg", "single kg", 0.5),
    GroceryUnitOption("g", "single gram", 100.0),
    GroceryUnitOption("L", "single L", 0.5),
    GroceryUnitOption("pack", "single pack", 1.0),
    GroceryUnitOption("dozen", "single dozen", 1.0)
)

fun unitShortLabelForPriceUnit(priceUnit: String?): String {
    return when (priceUnit?.lowercase(Locale.ROOT)?.trim()) {
        "single kg", "kg" -> "kg"
        "single gram", "g", "gm", "grams" -> "g"
        "single l", "l", "liter", "litre" -> "L"
        "single pack", "single set", "pack", "set" -> "pack"
        "single dozen", "dozen", "doz" -> "dozen"
        else -> "pcs"
    }
}

fun priceUnitForShortLabel(shortLabel: String): String {
    return GroceryUnitPresets.firstOrNull {
        it.shortLabel.equals(shortLabel.trim(), ignoreCase = true)
    }?.priceUnitKey ?: "single item"
}

fun formatGroceryNumber(value: Double): String {
    return if (abs(value - value.roundToInt()) < 0.001) {
        value.roundToInt().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }
}

fun formatGroceryQuantityLabel(numericQty: Double, unitShort: String): String {
    val numText = formatGroceryNumber(numericQty)
    return if (unitShort.isBlank() || unitShort == "pcs") {
        if (numericQty == 1.0) "1 pc" else "$numText pcs"
    } else {
        "$numText $unitShort"
    }
}

fun computeGroceryLineTotal(item: GroceryItemEntity): Double {
    val p = item.price ?: return 0.0
    val q = (item.numericQuantity ?: parseLeadingQuantity(item.quantity) ?: 1.0).coerceAtLeast(0.0)
    return p * q
}

fun parseLeadingQuantity(raw: String?): Double? {
    if (raw.isNullOrBlank()) return null
    val match = Regex("^\\s*(\\d+(?:\\.\\d+)?)").find(raw)
    return match?.groupValues?.getOrNull(1)?.toDoubleOrNull()
}

data class ParsedQuickGrocery(
    val name: String,
    val numericQuantity: Double,
    val unitShort: String,
    val quantityLabel: String,
    val aisle: GroceryAisle
)

fun parseQuickGroceryInput(rawInput: String): ParsedQuickGrocery {
    val trimmed = rawInput.trim()
    val pattern = Regex("^(\\d+(?:\\.\\d+)?)\\s*(kg|g|gm|l|ltr|pack|packs|pcs|pc|dozen|doz)?\\s+(.+)$", RegexOption.IGNORE_CASE)
    val match = pattern.find(trimmed)
    return if (match != null) {
        val qty = (match.groupValues[1].toDoubleOrNull() ?: 1.0).coerceAtLeast(0.5)
        val rawUnit = match.groupValues[2].lowercase(Locale.ROOT)
        val unitShort = when (rawUnit) {
            "kg" -> "kg"
            "g", "gm" -> "g"
            "l", "ltr" -> "L"
            "pack", "packs" -> "pack"
            "dozen", "doz" -> "dozen"
            else -> "pcs"
        }
        val itemName = match.groupValues[3].trim().replaceFirstChar { it.uppercase() }
        ParsedQuickGrocery(
            name = itemName,
            numericQuantity = qty,
            unitShort = unitShort,
            quantityLabel = formatGroceryQuantityLabel(qty, unitShort),
            aisle = GroceryAisle.detectFromItemName(itemName)
        )
    } else {
        val itemName = trimmed.replaceFirstChar { it.uppercase() }
        ParsedQuickGrocery(
            name = itemName,
            numericQuantity = 1.0,
            unitShort = "pcs",
            quantityLabel = "1 pc",
            aisle = GroceryAisle.detectFromItemName(itemName)
        )
    }
}

fun stepGroceryQuantity(item: GroceryItemEntity, direction: Int): GroceryItemEntity {
    val unitShort = unitShortLabelForPriceUnit(item.priceUnit).let { detected ->
        if (item.priceUnit != null) detected else {
            val qLower = item.quantity.lowercase(Locale.ROOT)
            when {
                qLower.contains("kg") -> "kg"
                qLower.contains("dozen") -> "dozen"
                qLower.contains("pack") -> "pack"
                Regex("\\b\\d+(\\.\\d+)?\\s*l\\b").containsMatchIn(qLower) -> "L"
                Regex("\\b\\d+(\\.\\d+)?\\s*g\\b").containsMatchIn(qLower) -> "g"
                else -> "pcs"
            }
        }
    }
    val step = when (unitShort) {
        "kg", "L" -> 0.5
        "g" -> 100.0
        else -> 1.0
    }
    val minQty = when (unitShort) {
        "kg", "L" -> 0.5
        "g" -> 50.0
        else -> 1.0
    }
    val current = item.numericQuantity ?: parseLeadingQuantity(item.quantity) ?: 1.0
    val next = (current + (direction * step)).coerceAtLeast(minQty)
    val rounded = if (step < 1.0) (next * 2.0).roundToInt() / 2.0 else next.roundToInt().toDouble()
    return item.copy(
        numericQuantity = rounded,
        quantity = formatGroceryQuantityLabel(rounded, unitShort),
        priceUnit = item.priceUnit ?: priceUnitForShortLabel(unitShort)
    )
}

data class GroceryStaple(
    val id: String,
    val name: String,
    val numericQuantity: Double = 1.0,
    val unitShort: String = "pcs",
    val aisleId: String = GroceryAisle.OTHER.id,
    val defaultPrice: Double? = null
) {
    val quantityLabel: String
        get() = formatGroceryQuantityLabel(numericQuantity, unitShort)

    val aisle: GroceryAisle
        get() = GroceryAisle.fromCategory(aisleId)
}

object GroceryStapleDefaults {
    fun defaultStaples(): List<GroceryStaple> = listOf(
        GroceryStaple("staple_milk", "Milk", 1.0, "L", GroceryAisle.DAIRY.id),
        GroceryStaple("staple_eggs", "Eggs", 1.0, "dozen", GroceryAisle.DAIRY.id),
        GroceryStaple("staple_bread", "Whole Wheat Bread", 1.0, "pack", GroceryAisle.BAKERY.id),
        GroceryStaple("staple_bananas", "Bananas", 1.0, "dozen", GroceryAisle.PRODUCE.id),
        GroceryStaple("staple_tomatoes", "Tomatoes", 1.0, "kg", GroceryAisle.PRODUCE.id),
        GroceryStaple("staple_onions", "Onions", 1.0, "kg", GroceryAisle.PRODUCE.id),
        GroceryStaple("staple_rice", "Basmati Rice", 2.0, "kg", GroceryAisle.PANTRY.id),
        GroceryStaple("staple_oil", "Cooking Oil", 1.0, "L", GroceryAisle.PANTRY.id),
        GroceryStaple("staple_yogurt", "Greek Yogurt / Curd", 1.0, "pack", GroceryAisle.DAIRY.id),
        GroceryStaple("staple_chicken", "Chicken Breast", 1.0, "kg", GroceryAisle.MEAT.id),
        GroceryStaple("staple_coffee", "Coffee / Tea", 1.0, "pack", GroceryAisle.BEVERAGES.id),
        GroceryStaple("staple_dishsoap", "Dishwash Liquid", 1.0, "pack", GroceryAisle.HOUSEHOLD.id)
    )

    fun toJson(list: List<GroceryStaple>): String {
        val arr = JSONArray()
        list.forEach { s ->
            val obj = JSONObject().apply {
                put("id", s.id)
                put("name", s.name)
                put("numericQuantity", s.numericQuantity)
                put("unitShort", s.unitShort)
                put("aisleId", s.aisleId)
                if (s.defaultPrice != null) put("defaultPrice", s.defaultPrice)
            }
            arr.put(obj)
        }
        return arr.toString()
    }

    fun fromJson(raw: String?): List<GroceryStaple>? {
        if (raw.isNullOrBlank()) return null
        return try {
            val arr = JSONArray(raw)
            val result = mutableListOf<GroceryStaple>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isBlank()) continue
                result.add(
                    GroceryStaple(
                        id = obj.optString("id", "staple_$i"),
                        name = name,
                        numericQuantity = obj.optDouble("numericQuantity", 1.0).coerceAtLeast(0.5),
                        unitShort = obj.optString("unitShort", "pcs"),
                        aisleId = obj.optString("aisleId", GroceryAisle.OTHER.id),
                        defaultPrice = if (obj.has("defaultPrice") && !obj.isNull("defaultPrice")) obj.optDouble("defaultPrice") else null
                    )
                )
            }
            result
        } catch (_: Exception) {
            null
        }
    }
}

fun formatGroceryListForShare(
    items: List<GroceryItemEntity>,
    remainingOnly: Boolean
): String {
    val target = if (remainingOnly) items.filter { !it.completed } else items
    if (target.isEmpty()) return "TrackWise Grocery List — no items to share."
    val grouped = target.groupBy { GroceryAisle.fromCategory(it.category) }
    val orderedAisles = GroceryAisle.entries.filter { grouped.containsKey(it) }
    var estimatedTotal = 0.0
    return buildString {
        appendLine(if (remainingOnly) "TrackWise Grocery List (To Buy)" else "TrackWise Grocery List (Full)")
        appendLine("────────────────────────")
        orderedAisles.forEach { aisle ->
            val aisleItems = grouped[aisle].orEmpty()
            appendLine()
            appendLine("${aisle.label} (${aisleItems.size})")
            aisleItems.forEach { item ->
                val box = if (item.completed) "[x]" else "[ ]"
                val lineCost = computeGroceryLineTotal(item)
                estimatedTotal += lineCost
                val priceTag = if (lineCost > 0.0) " • ₹${formatGroceryNumber(lineCost)}" else ""
                appendLine("$box ${item.name} — ${item.quantity.ifBlank { "1 pc" }}$priceTag")
            }
        }
        if (estimatedTotal > 0.0) {
            appendLine()
            append("Estimated Total: ₹${formatGroceryNumber(estimatedTotal)}")
        }
    }.trim()
}
