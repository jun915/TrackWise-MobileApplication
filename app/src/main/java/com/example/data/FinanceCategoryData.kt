package com.example.data

import android.content.Context
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.vector.ImageVector
import org.json.JSONArray
import org.json.JSONObject

data class FinanceCategoryItem(
    val id: String,
    val name: String,
    val type: String, // "expense", "income", "savings"
    val iconKey: String,
    val colorHex: Long = 0xFFF59E0B
)

object FinanceCategoryDefaults {

    val expenseCategories: SnapshotStateList<FinanceCategoryItem> = mutableStateListOf(
        FinanceCategoryItem("exp_1", "Shopping", "expense", "shopping", 0xFFF59E0B),
        FinanceCategoryItem("exp_2", "Food", "expense", "food", 0xFF10B981),
        FinanceCategoryItem("exp_3", "Phone", "expense", "phone", 0xFFEC4899),
        FinanceCategoryItem("exp_4", "Entertainment", "expense", "entertainment", 0xFF8B5CF6),
        FinanceCategoryItem("exp_5", "Education", "expense", "education", 0xFF3B82F6),
        FinanceCategoryItem("exp_6", "Beauty", "expense", "beauty", 0xFFEF4444),
        FinanceCategoryItem("exp_7", "Sports", "expense", "sports", 0xFF10B981),
        FinanceCategoryItem("exp_8", "Social", "expense", "social", 0xFF06B6D4),
        FinanceCategoryItem("exp_9", "Transportation", "expense", "transportation", 0xFFF59E0B),
        FinanceCategoryItem("exp_10", "Clothing", "expense", "clothing", 0xFF8B5CF6),
        FinanceCategoryItem("exp_11", "Car", "expense", "car", 0xFF3B82F6),
        FinanceCategoryItem("exp_14", "Electronics", "expense", "electronics", 0xFF06B6D4),
        FinanceCategoryItem("exp_15", "Travel", "expense", "travel", 0xFFF59E0B),
        FinanceCategoryItem("exp_16", "Health", "expense", "health", 0xFFEF4444),
        FinanceCategoryItem("exp_17", "Pets", "expense", "pets", 0xFF10B981),
        FinanceCategoryItem("exp_18", "Repairs", "expense", "repairs", 0xFF8B5CF6),
        FinanceCategoryItem("exp_19", "Housing", "expense", "housing", 0xFF3B82F6),
        FinanceCategoryItem("exp_20", "Home", "expense", "home", 0xFF06B6D4),
        FinanceCategoryItem("exp_21", "Gifts", "expense", "gifts", 0xFFEC4899),
        FinanceCategoryItem("exp_22", "Donations", "expense", "donations", 0xFF10B981),
        FinanceCategoryItem("exp_24", "Snacks", "expense", "snacks", 0xFFEF4444),
        FinanceCategoryItem("exp_25", "Kids", "expense", "kids", 0xFF8B5CF6),
        FinanceCategoryItem("exp_26", "Vegetables", "expense", "vegetables", 0xFF10B981),
        FinanceCategoryItem("exp_27", "Fruits", "expense", "fruits", 0xFFF59E0B)
    )

    val incomeCategories: SnapshotStateList<FinanceCategoryItem> = mutableStateListOf(
        FinanceCategoryItem("inc_1", "Salary", "income", "salary", 0xFFF59E0B),
        FinanceCategoryItem("inc_2", "Investments", "income", "investments", 0xFF10B981),
        FinanceCategoryItem("inc_3", "Part-Time", "income", "part_time", 0xFF3B82F6),
        FinanceCategoryItem("inc_4", "Bonus", "income", "bonus", 0xFF8B5CF6),
        FinanceCategoryItem("inc_5", "Others", "income", "others", 0xFF06B6D4)
    )

    val savingsCategories: SnapshotStateList<FinanceCategoryItem> = mutableStateListOf(
        FinanceCategoryItem("sav_1", "Emergency Fund", "savings", "emergency", 0xFF3B82F6),
        FinanceCategoryItem("sav_2", "Fixed Deposit", "savings", "fd", 0xFF10B981),
        FinanceCategoryItem("sav_3", "Retirement", "savings", "retirement", 0xFF8B5CF6),
        FinanceCategoryItem("sav_4", "Mutual Funds", "savings", "mutual_funds", 0xFFF59E0B),
        FinanceCategoryItem("sav_5", "Gold", "savings", "gold", 0xFFEAB308),
        FinanceCategoryItem("sav_6", "Real Estate", "savings", "real_estate", 0xFF06B6D4),
        FinanceCategoryItem("sav_7", "Savings Account", "savings", "savings_account", 0xFF10B981),
        FinanceCategoryItem("sav_8", "Piggy Bank", "savings", "piggy_bank", 0xFFEC4899),
        FinanceCategoryItem("sav_9", "Stocks", "savings", "stocks", 0xFF3B82F6),
        FinanceCategoryItem("sav_10", "Crypto", "savings", "crypto", 0xFF8B5CF6),
        FinanceCategoryItem("sav_11", "Silver", "savings", "silver", 0xFF94A3B8),
        FinanceCategoryItem("sav_12", "EPF", "savings", "epf", 0xFF4F46E5),
        FinanceCategoryItem("sav_13", "NPS", "savings", "nps", 0xFFF97316),
        FinanceCategoryItem("sav_14", "PPF", "savings", "ppf", 0xFF16A34A),
        FinanceCategoryItem("sav_15", "Savings bank account", "savings", "savings_bank_account", 0xFF10B981),
        FinanceCategoryItem("sav_16", "Property", "savings", "property", 0xFF06B6D4),
        FinanceCategoryItem("sav_17", "FD", "savings", "fd", 0xFF10B981),
        FinanceCategoryItem("sav_18", "RD", "savings", "rd", 0xFF0891B2),
        FinanceCategoryItem("sav_19", "LIC", "savings", "lic", 0xFFE11D48),
        FinanceCategoryItem("sav_20", "Others", "savings", "others", 0xFF6B7280)
    )

    private fun serializeList(list: List<FinanceCategoryItem>): String {
        val array = JSONArray()
        list.forEach { item ->
            val obj = JSONObject()
            obj.put("id", item.id)
            obj.put("name", item.name)
            obj.put("type", item.type)
            obj.put("iconKey", item.iconKey)
            obj.put("colorHex", item.colorHex)
            array.put(obj)
        }
        return array.toString()
    }

    private fun deserializeList(json: String): List<FinanceCategoryItem> {
        val result = mutableListOf<FinanceCategoryItem>()
        try {
            val array = JSONArray(json)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                result.add(
                    FinanceCategoryItem(
                        id = obj.optString("id", "cat_$i"),
                        name = obj.getString("name"),
                        type = obj.optString("type", "expense"),
                        iconKey = obj.optString("iconKey", "others"),
                        colorHex = obj.optLong("colorHex", 0xFFF59E0B)
                    )
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun saveCategories(context: Context) {
        try {
            val prefs = context.getSharedPreferences("trackwise_finance_categories", Context.MODE_PRIVATE)
            val editor = prefs.edit()
            editor.putString("expense_categories_json", serializeList(expenseCategories))
            editor.putString("income_categories_json", serializeList(incomeCategories))
            editor.putString("savings_categories_json", serializeList(savingsCategories))
            editor.apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadCategories(context: Context) {
        try {
            val prefs = context.getSharedPreferences("trackwise_finance_categories", Context.MODE_PRIVATE)
            val expJson = prefs.getString("expense_categories_json", null)
            val incJson = prefs.getString("income_categories_json", null)
            val savJson = prefs.getString("savings_categories_json", null)

            if (!expJson.isNullOrBlank()) {
                val list = deserializeList(expJson).filter { !it.name.equals("Lottery", ignoreCase = true) }
                if (list.isNotEmpty()) {
                    expenseCategories.clear()
                    expenseCategories.addAll(list)
                }
            }
            if (!incJson.isNullOrBlank()) {
                val list = deserializeList(incJson)
                if (list.isNotEmpty()) {
                    incomeCategories.clear()
                    incomeCategories.addAll(list)
                }
            }
            if (!savJson.isNullOrBlank()) {
                val list = deserializeList(savJson)
                if (list.isNotEmpty()) {
                    savingsCategories.clear()
                    savingsCategories.addAll(list)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun exportToJsonObject(context: Context): JSONObject {
        loadCategories(context)
        return JSONObject().apply {
            put("expense", JSONArray(serializeList(expenseCategories)))
            put("income", JSONArray(serializeList(incomeCategories)))
            put("savings", JSONArray(serializeList(savingsCategories)))
        }
    }

    fun importFromJsonObject(context: Context, obj: JSONObject): Int {
        var total = 0
        try {
            obj.optJSONArray("expense")?.let { arr ->
                val list = deserializeList(arr.toString()).filter { !it.name.equals("Lottery", ignoreCase = true) }
                if (list.isNotEmpty()) {
                    expenseCategories.clear()
                    expenseCategories.addAll(list)
                    total += list.size
                }
            }
            obj.optJSONArray("income")?.let { arr ->
                val list = deserializeList(arr.toString())
                if (list.isNotEmpty()) {
                    incomeCategories.clear()
                    incomeCategories.addAll(list)
                    total += list.size
                }
            }
            obj.optJSONArray("savings")?.let { arr ->
                val list = deserializeList(arr.toString())
                if (list.isNotEmpty()) {
                    savingsCategories.clear()
                    savingsCategories.addAll(list)
                    total += list.size
                }
            }
            if (total > 0) {
                saveCategories(context)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return total
    }

    fun moveCategoryUp(list: SnapshotStateList<FinanceCategoryItem>, index: Int) {
        if (index > 0 && index < list.size) {
            val item = list.removeAt(index)
            list.add(index - 1, item)
        }
    }

    fun moveCategoryDown(list: SnapshotStateList<FinanceCategoryItem>, index: Int) {
        if (index >= 0 && index < list.size - 1) {
            val item = list.removeAt(index)
            list.add(index + 1, item)
        }
    }

    fun getCategoryIcon(key: String): ImageVector {
        com.example.ui.CuratedIconCatalog.resolveVectorOrNull(key)?.let { return it }
        val allCategories = expenseCategories + incomeCategories + savingsCategories
        val resolvedKey = allCategories.find { it.name.equals(key, ignoreCase = true) }?.iconKey ?: key
        com.example.ui.CuratedIconCatalog.resolveVectorOrNull(resolvedKey)?.let { return it }
        return when (resolvedKey.lowercase()) {
            "shopping" -> Icons.Rounded.ShoppingBag
            "food" -> Icons.Rounded.Restaurant
            "phone" -> Icons.Rounded.Smartphone
            "entertainment" -> Icons.Rounded.SportsEsports
            "education" -> Icons.Rounded.School
            "beauty" -> Icons.Rounded.ContentCut
            "sports" -> Icons.Rounded.FitnessCenter
            "social" -> Icons.Rounded.Groups
            "transportation" -> Icons.Rounded.DirectionsBus
            "clothing" -> Icons.Rounded.Checkroom
            "car" -> Icons.Rounded.DirectionsCar
            "alcohol" -> Icons.Rounded.LocalBar
            "cigarettes" -> Icons.Rounded.SmokingRooms
            "electronics" -> Icons.Rounded.Devices
            "travel" -> Icons.Rounded.FlightTakeoff
            "health" -> com.example.ui.AppCustomGlyphs.MedicineCapsule
            "pets" -> Icons.Rounded.Pets
            "repairs" -> Icons.Rounded.Handyman
            "housing" -> Icons.Rounded.HomeWork
            "home" -> Icons.Rounded.House
            "gifts" -> com.example.ui.AppCustomGlyphs.WishlistGift
            "donations" -> Icons.Rounded.VolunteerActivism
            "lottery" -> Icons.Rounded.Casino
            "snacks" -> Icons.Rounded.Fastfood
            "kids" -> Icons.Rounded.ChildFriendly
            "vegetables" -> com.example.ui.AppCustomGlyphs.GroceryBasket
            "fruits" -> Icons.Rounded.Eco
            "salary" -> Icons.Rounded.Work
            "investments" -> Icons.Rounded.TrendingUp
            "part_time" -> Icons.Rounded.WorkHistory
            "bonus" -> Icons.Rounded.WorkspacePremium
            "emergency" -> Icons.Rounded.VerifiedUser
            "fd" -> com.example.ui.AppCustomGlyphs.NetWorthVault
            "retirement" -> Icons.Rounded.BeachAccess
            "mutual_funds" -> Icons.Rounded.PieChart
            "gold" -> Icons.Rounded.Diamond
            "real_estate" -> Icons.Rounded.Apartment
            "savings_account" -> Icons.Rounded.AccountBalance
            "piggy_bank" -> Icons.Rounded.Savings
            "stocks" -> com.example.ui.AppCustomGlyphs.StockCandlesticks
            "crypto" -> Icons.Rounded.CurrencyBitcoin
            "silver" -> Icons.Rounded.Toll
            "epf" -> Icons.Rounded.Badge
            "nps" -> Icons.Rounded.Elderly
            "ppf" -> Icons.Rounded.AssuredWorkload
            "savings_bank_account" -> com.example.ui.AppCustomGlyphs.FinanceBanknote
            "property" -> Icons.Rounded.Villa
            "rd" -> Icons.Rounded.Autorenew
            "lic" -> Icons.Rounded.HealthAndSafety
            "settings" -> Icons.Rounded.AddCircleOutline
            else -> Icons.Rounded.GridView
        }
    }
}
