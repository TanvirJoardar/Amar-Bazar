package com.example.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.CategoryDao
import com.example.data.dao.ExtraExpenseDao
import com.example.data.dao.ItemDao
import com.example.data.dao.ItemPurchaseDao
import com.example.data.dao.MonthDao
import com.example.data.model.CategoryEntity
import com.example.data.model.ExtraExpenseEntity
import com.example.data.model.ItemEntity
import com.example.data.model.ItemPurchaseEntity
import com.example.data.model.MonthEntity
import com.example.meal.data.dao.AiConfigDao
import com.example.meal.data.dao.FoodDao
import com.example.meal.data.dao.GroceryListDao
import com.example.meal.data.dao.MealPlanDao
import com.example.meal.data.model.AiConfigurationEntity
import com.example.meal.data.model.CurryFishMappingEntity
import com.example.meal.data.model.FoodCategoryEntity
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodItemIngredientEntity
import com.example.meal.data.model.GroceryListEntity
import com.example.meal.data.model.GroceryListItemEntity
import com.example.meal.data.model.IngredientEntity
import com.example.meal.data.model.MealPlanDayEntity
import com.example.meal.data.model.MealPlanEntity
import com.example.meal.data.model.OfflineMealPlanCacheEntity

@Database(
    entities = [
        CategoryEntity::class,
        MonthEntity::class,
        ItemEntity::class,
        ExtraExpenseEntity::class,
        ItemPurchaseEntity::class,
        FoodCategoryEntity::class,
        FoodItemEntity::class,
        IngredientEntity::class,
        FoodItemIngredientEntity::class,
        MealPlanEntity::class,
        MealPlanDayEntity::class,
        GroceryListEntity::class,
        GroceryListItemEntity::class,
        AiConfigurationEntity::class,
        CurryFishMappingEntity::class,
        OfflineMealPlanCacheEntity::class
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun categoryDao(): CategoryDao
    abstract fun monthDao(): MonthDao
    abstract fun itemDao(): ItemDao
    abstract fun extraExpenseDao(): ExtraExpenseDao
    abstract fun itemPurchaseDao(): ItemPurchaseDao

    // Meal Planner & Grocery Planner DAOs
    abstract fun foodDao(): FoodDao
    abstract fun mealPlanDao(): MealPlanDao
    abstract fun groceryListDao(): GroceryListDao
    abstract fun aiConfigDao(): AiConfigDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `item_purchases` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `itemId` INTEGER NOT NULL,
                        `monthKey` TEXT NOT NULL,
                        `qty` REAL NOT NULL,
                        `price` REAL NOT NULL,
                        `date` TEXT NOT NULL,
                        `note` TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_purchases_itemId` ON `item_purchases` (`itemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_item_purchases_monthKey` ON `item_purchases` (`monthKey`)")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_categories` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `description` TEXT NOT NULL,
                        `categoryType` TEXT NOT NULL,
                        `mealSlot` TEXT NOT NULL,
                        `sortOrder` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `categoryId` INTEGER NOT NULL,
                        `foodType` TEXT NOT NULL,
                        `isVegetarian` INTEGER NOT NULL,
                        `containsFish` INTEGER NOT NULL,
                        `containsMeat` INTEGER NOT NULL,
                        `containsEgg` INTEGER NOT NULL,
                        `isBhorta` INTEGER NOT NULL,
                        `isDal` INTEGER NOT NULL,
                        `isSkinFry` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        FOREIGN KEY(`categoryId`) REFERENCES `food_categories`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_items_categoryId` ON `food_items` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_items_foodType` ON `food_items` (`foodType`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_items_isActive` ON `food_items` (`isActive`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ingredients` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `category` TEXT NOT NULL,
                        `defaultUnit` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_ingredients_name` ON `ingredients` (`name`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `food_item_ingredients` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `foodItemId` INTEGER NOT NULL,
                        `ingredientId` INTEGER NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        FOREIGN KEY(`foodItemId`) REFERENCES `food_items`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`ingredientId`) REFERENCES `ingredients`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_item_ingredients_foodItemId` ON `food_item_ingredients` (`foodItemId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_food_item_ingredients_ingredientId` ON `food_item_ingredients` (`ingredientId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plans` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `month` INTEGER NOT NULL,
                        `year` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_meal_plans_month_year` ON `meal_plans` (`month`, `year`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `meal_plan_days` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealPlanId` INTEGER NOT NULL,
                        `date` TEXT NOT NULL,
                        `dayName` TEXT NOT NULL,
                        `weekNumber` INTEGER NOT NULL,
                        `breakfastBaseItem` TEXT NOT NULL,
                        `breakfastItemIdsJson` TEXT NOT NULL,
                        `breakfastLocked` INTEGER NOT NULL,
                        `lunchBaseItem` TEXT NOT NULL,
                        `lunchVegetableIdsJson` TEXT NOT NULL,
                        `lunchCurryIdsJson` TEXT NOT NULL,
                        `lunchBhortaIdsJson` TEXT NOT NULL,
                        `lunchDalIncluded` INTEGER NOT NULL,
                        `lunchSaladIdsJson` TEXT NOT NULL,
                        `lunchExtraIdsJson` TEXT NOT NULL,
                        `lunchLocked` INTEGER NOT NULL,
                        `dinnerBaseItem` TEXT NOT NULL,
                        `dinnerItemIdsJson` TEXT NOT NULL,
                        `dinnerLocked` INTEGER NOT NULL,
                        `mealType` TEXT NOT NULL,
                        `validationStatus` TEXT NOT NULL,
                        `validationErrorsJson` TEXT NOT NULL,
                        FOREIGN KEY(`mealPlanId`) REFERENCES `meal_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_plan_days_mealPlanId` ON `meal_plan_days` (`mealPlanId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_meal_plan_days_date` ON `meal_plan_days` (`date`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grocery_lists` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `mealPlanId` INTEGER NOT NULL,
                        `weekNumber` INTEGER NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `isMonthlyList` INTEGER NOT NULL,
                        `servings` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`mealPlanId`) REFERENCES `meal_plans`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_lists_mealPlanId` ON `grocery_lists` (`mealPlanId`)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_grocery_lists_mealPlanId_weekNumber` ON `grocery_lists` (`mealPlanId`, `weekNumber`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `grocery_list_items` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `groceryListId` INTEGER NOT NULL,
                        `ingredientId` INTEGER,
                        `itemName` TEXT NOT NULL,
                        `categoryName` TEXT NOT NULL,
                        `quantity` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `isPurchased` INTEGER NOT NULL,
                        `isCustom` INTEGER NOT NULL,
                        FOREIGN KEY(`groceryListId`) REFERENCES `grocery_lists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`ingredientId`) REFERENCES `ingredients`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_list_items_groceryListId` ON `grocery_list_items` (`groceryListId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_grocery_list_items_ingredientId` ON `grocery_list_items` (`ingredientId`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `ai_configuration` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `provider` TEXT NOT NULL,
                        `selectedModel` TEXT NOT NULL,
                        `encryptedApiKeyReference` TEXT NOT NULL,
                        `lastConnectionStatus` TEXT NOT NULL,
                        `lastStatusMessage` TEXT NOT NULL,
                        `updatedAt` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `food_items` ADD COLUMN `itemCode` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `curry_fish_mappings` (
                        `curryFoodId` INTEGER PRIMARY KEY NOT NULL,
                        `allowedFishIdsJson` TEXT NOT NULL DEFAULT '[]',
                        `updatedAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `offline_meal_plan_cache` (
                        `id` INTEGER PRIMARY KEY NOT NULL,
                        `planType` TEXT NOT NULL,
                        `startDate` TEXT NOT NULL,
                        `endDate` TEXT NOT NULL,
                        `dalMin` INTEGER NOT NULL,
                        `saladProb` REAL NOT NULL,
                        `maxAttempts` INTEGER NOT NULL,
                        `planJson` TEXT NOT NULL,
                        `warningsJson` TEXT NOT NULL DEFAULT '[]',
                        `createdAt` INTEGER NOT NULL DEFAULT 0
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `meal_plans` ADD COLUMN `source` TEXT NOT NULL DEFAULT 'AI'")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "amar_bazar.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration(false)
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
