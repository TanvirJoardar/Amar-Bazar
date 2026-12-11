package com.example.meal

import android.content.Context
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.model.CategoryEntity
import com.example.data.model.ItemEntity
import com.example.data.model.MonthEntity
import com.example.meal.data.model.AiConnectionStatus
import com.example.meal.data.model.FoodItemEntity
import com.example.meal.data.model.FoodType
import com.example.meal.data.remote.GeminiApiService
import com.example.meal.data.remote.GeminiCallResult
import com.example.meal.data.remote.GeminiCandidate
import com.example.meal.data.remote.GeminiClient
import com.example.meal.data.remote.GeminiContent
import com.example.meal.data.remote.GeminiGenerateRequest
import com.example.meal.data.remote.GeminiGenerateResponse
import com.example.meal.data.remote.GeminiModelInfo
import com.example.meal.data.remote.GeminiModelsResponse
import com.example.meal.data.remote.GeminiPart
import com.example.meal.data.repository.MealGenerationOutcome
import com.example.meal.data.repository.MealRepository
import com.example.meal.data.repository.PendingMealPlanReview
import com.example.meal.data.security.ApiKeyCryptoHelper
import com.example.meal.data.seed.MealDatabaseSeeder
import com.example.meal.domain.MealCalendarHelper
import com.example.meal.domain.MealJsonCodec
import com.example.meal.domain.MealPlanPromptBuilder
import com.example.meal.domain.MealPlanValidator
import com.example.meal.domain.ParsedDayPlan
import com.example.meal.ui.AiConfigScreen
import com.example.meal.ui.AiConfigUiState
import com.example.meal.ui.AppSection
import com.example.meal.ui.FoodManagementScreen
import com.example.meal.ui.MealDrawerContent
import com.example.meal.ui.MealGenerationUiState
import com.example.meal.ui.MealListScreen
import com.example.meal.ui.MealListTab
import com.example.meal.ui.MealPlanReviewDecisionCard
import com.example.meal.ui.MealPlanScreen
import com.example.meal.ui.MealPlannerMode
import com.example.meal.ui.MealSubsection
import com.example.meal.ui.MealViewModel
import com.example.meal.ui.OfflinePlannerUiState
import com.example.meal.ui.ParsedDayPreviewCard
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONArray
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import retrofit2.Response

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MealIntegrationRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var cryptoHelper: ApiKeyCryptoHelper

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        cryptoHelper = ApiKeyCryptoHelper(context)
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `seeder inserts all 9 categories and 85 Bengali food items idempotently`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        // Call a second time to verify idempotency
        MealDatabaseSeeder.ensureSeeded(db)

        val categories = db.foodDao().getAllCategoriesSync()
        val foods = db.foodDao().getAllFoodItemsSync()
        assertEquals(9, categories.size)
        assertEquals(85, foods.size)

        val breakfastCat = categories.first { it.name == "সকালের খাবার" }
        assertEquals(19, foods.count { it.categoryId == breakfastCat.id })
        assertEquals(66, foods.count { it.categoryId != breakfastCat.id })

        val muroGhonto = foods.first { it.itemCode == "C20" }
        assertEquals("মুড়ো ঘণ্টো", muroGhonto.name)
        assertEquals(FoodType.CURRY, muroGhonto.foodType)
        assertTrue(muroGhonto.containsFish)

        val fishBhorta = foods.first { it.itemCode == "BH07" }
        assertEquals("মাছ ভর্তা", fishBhorta.name)
        assertFalse(fishBhorta.containsFish)
        assertTrue(fishBhorta.isBhorta)

        val skinFry = foods.first { it.itemCode == "F08" }
        assertEquals("চামড়া ভাজি", skinFry.name)
        assertFalse(skinFry.containsMeat)
        assertTrue(skinFry.isSkinFry)

        val dalItem = foods.first { it.itemCode == "D01" }
        assertEquals("ডাল রান্না", dalItem.name)
        assertTrue(dalItem.isDal)

        val foodNames = foods.map { it.name }.toSet()
        listOf(
            "হোটেল থেকে ডাল ভাজি", "ধাপড়া", "ডিম দিয়ে ভাত ভাজি",
            "মাছ ভর্তা", "কচুর পাতা ঘণ্ট", "পাতাকপি-ডাল ভাজি", "ফুলকপি-আলু ভাজি",
            "মিচুড়ি", "ডিম ডাল", "ডিম আলু", "মেটে আলু", "মুলা-বেগুন", "মুড়ো ঘণ্টো",
            "গরুর ফেফসা", "গরুর মগজ", "ব্রয়লার মুরগি", "সোনালী মুরগি",
            "টাকি", "পাকাল", "জিয়েল", "লেবু", "ডাল রান্না"
        ).forEach { expected ->
            assertTrue("Expected seeded food '$expected'", expected in foodNames)
        }
    }

    @Test
    fun `legacy catalog upgrades cleanly to 85 items while preserving user checklist and recipes`() = runTest {
        val foodDao = db.foodDao()
        val oldBreakfastId = foodDao.insertCategory(
            com.example.meal.data.model.FoodCategoryEntity(
                name = "সকালের শর্ট টাইম খাবার",
                categoryType = com.example.meal.data.model.CategoryType.BREAKFAST_SHORT,
                mealSlot = com.example.meal.data.model.MealSlot.BREAKFAST,
                sortOrder = 1
            )
        )
        val oldVegId = foodDao.insertCategory(
            com.example.meal.data.model.FoodCategoryEntity(
                name = "দুপুরের সবজি",
                categoryType = com.example.meal.data.model.CategoryType.LUNCH_VEGETABLE,
                mealSlot = com.example.meal.data.model.MealSlot.LUNCH,
                sortOrder = 2
            )
        )
        val oldProteinId = foodDao.insertCategory(
            com.example.meal.data.model.FoodCategoryEntity(
                name = "মাছ ও মাংস",
                categoryType = com.example.meal.data.model.CategoryType.LUNCH_PROTEIN,
                mealSlot = com.example.meal.data.model.MealSlot.LUNCH,
                sortOrder = 3
            )
        )
        val semaiId = foodDao.insertFoodItem(FoodItemEntity(name = "সেমাই/সুজি", categoryId = oldBreakfastId, foodType = FoodType.BREAKFAST_SHORT, isActive = false))
        val dalId = foodDao.insertFoodItem(FoodItemEntity(name = "ডাল রান্না", categoryId = oldVegId, foodType = FoodType.DAL, isDal = true))
        val muroId = foodDao.insertFoodItem(FoodItemEntity(name = "মুড়ো ঘণ্টো", categoryId = oldProteinId, foodType = FoodType.FISH, containsFish = true))

        // Custom recipe attached to dalId before upgrade
        val customIngId = foodDao.insertIngredient(
            com.example.meal.data.model.IngredientEntity(name = "মসুর ডাল কাস্টম", category = "ডাল", defaultUnit = "গ্রাম")
        )
        foodDao.insertFoodItemIngredient(
            com.example.meal.data.model.FoodItemIngredientEntity(foodItemId = dalId, ingredientId = customIngId, quantity = 333.0, unit = "গ্রাম")
        )

        MealDatabaseSeeder.ensureSeeded(db)

        val upgradedCats = foodDao.getAllCategoriesSync()
        val upgradedFoods = foodDao.getAllFoodItemsSync()
        assertEquals(9, upgradedCats.size)
        assertEquals(85, upgradedFoods.size)

        val upgradedSemai = upgradedFoods.first { it.id == semaiId }
        assertEquals("সেমাই", upgradedSemai.name)
        assertFalse("User unchecked state must be preserved", upgradedSemai.isActive)

        val upgradedDal = upgradedFoods.first { it.id == dalId }
        assertEquals("D01", upgradedDal.itemCode)
        val preservedRecipes = foodDao.getAllRecipeIngredientsSync().filter { it.foodItemId == dalId }
        assertEquals(1, preservedRecipes.size)
        assertEquals(333.0, preservedRecipes[0].quantity, 0.001)

        val upgradedMuro = upgradedFoods.first { it.id == muroId }
        assertEquals("C20", upgradedMuro.itemCode)
        assertEquals(FoodType.CURRY, upgradedMuro.foodType)
        assertTrue(upgradedMuro.containsFish)
    }

    @Test
    fun `food CRUD enable disable move category and recipe management`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val repo = MealRepository(db, cryptoHelper)
        val cats = db.foodDao().getAllCategoriesSync()

        // Add custom category & custom item
        val newCatId = repo.addCategory("নতুন স্ন্যাকস", "বিকাল/সকাল", "ANY", "CUSTOM")
        val itemId = repo.addFoodItem(
            FoodItemEntity(name = "হালকা স্যুপ", categoryId = newCatId, foodType = FoodType.CUSTOM, isVegetarian = true)
        )
        val added = db.foodDao().getAllFoodItemsSync().first { it.id == itemId }
        assertTrue(added.isActive)

        // Toggle active -> disabled
        repo.toggleFoodActive(added)
        val toggled = db.foodDao().getAllFoodItemsSync().first { it.id == itemId }
        assertFalse(toggled.isActive)

        // Move to another category
        val targetCatId = cats.first().id
        repo.moveFoodToCategory(toggled, targetCatId)
        val moved = db.foodDao().getAllFoodItemsSync().first { it.id == itemId }
        assertEquals(targetCatId, moved.categoryId)

        // Add & update recipe ingredient
        repo.addIngredientToFood(itemId, "গাজর", "সবজি ও শাক", 250.0, "গ্রাম")
        val recipes = db.foodDao().getAllRecipeIngredientsSync().filter { it.foodItemId == itemId }
        assertEquals(1, recipes.size)
        assertEquals("গাজর", recipes[0].ingredientName)
    }

    @Test
    fun `AI config validation handles invalid key error model error verification and invalidation`() = runTest {
        val fakeService = FakeGeminiService()
        val repo = MealRepository(db, cryptoHelper, GeminiClient(fakeService))

        // 1. Empty key rejected
        val emptyRes = repo.testConnection("", "gemini-2.5-flash")
        assertTrue(emptyRes is GeminiCallResult.Failure)

        // 2. HTTP 401 rejected & secret never exposed
        fakeService.nextHttpCode = 401
        val badKeyRes = repo.testConnection("SECRET_TEST_KEY_123", "gemini-2.5-flash")
        assertTrue(badKeyRes is GeminiCallResult.Failure)
        assertFalse((badKeyRes as GeminiCallResult.Failure).userMessage.contains("SECRET_TEST_KEY_123"))
        assertEquals(AiConnectionStatus.FAILED, db.aiConfigDao().getConfigSync()?.lastConnectionStatus)

        // 3. HTTP 404 unsupported model rejected
        fakeService.nextHttpCode = 404
        val badModelRes = repo.testConnection("SECRET_TEST_KEY_123", "unknown-model")
        assertTrue(badModelRes is GeminiCallResult.Failure)

        // 4. Valid connection sets VERIFIED
        fakeService.nextHttpCode = 200
        fakeService.nextGenerateJson = "{\"ok\": true, \"status\": \"connected\"}"
        val okRes = repo.testConnection("SECRET_TEST_KEY_123", "gemini-2.5-flash")
        assertTrue(okRes is GeminiCallResult.Success)
        assertEquals(AiConnectionStatus.VERIFIED, db.aiConfigDao().getConfigSync()?.lastConnectionStatus)
        assertEquals("SECRET_TEST_KEY_123", repo.loadDecryptedApiKey())

        // 5. Changing model invalidates verification back to UNVERIFIED
        repo.invalidateAiVerification("gemini-2.5-pro")
        assertEquals(AiConnectionStatus.UNVERIFIED, db.aiConfigDao().getConfigSync()?.lastConnectionStatus)
    }

    @Test
    fun `meal generation validates AI response blocks unverified AI and transfers groceries to Bazar`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        // Seed Bazar baseline month & category
        db.monthDao().insertMonth(MonthEntity("2025-02", budget = 20000.0))
        val bazarCatId = db.categoryDao().insertCategory(CategoryEntity(name = "সবজি", emoji = "🥬", sortOrder = 1))
        db.itemDao().insertItem(
            ItemEntity(
                monthKey = "2025-02", categoryId = bazarCatId, name = "আলু",
                buyQty = 1.0, buyUnit = "কেজি", rate = 40.0, refQty = 1.0, refUnit = "কেজি",
                estimated = 40.0, actualPrice = null, done = false, disabled = false, sortOrder = 1
            )
        )

        val fakeService = FakeGeminiService()
        val repo = MealRepository(db, cryptoHelper, GeminiClient(fakeService))

        // Unverified AI blocks generation
        val blocked = repo.generateMonthlyPlan(2, 2025)
        assertTrue(blocked is MealGenerationOutcome.ApiError)

        // Verify connection
        fakeService.nextHttpCode = 200
        fakeService.nextGenerateJson = "{\"ok\": true}"
        repo.testConnection("VALID_KEY", "gemini-2.5-flash")

        // Generate valid 28-day Feb 2025 plan using actual seeded IDs
        val foods = db.foodDao().getAllFoodItemsSync()
        val validPlanJson = buildValidPlanJsonFromSeeded(foods, 2, 2025)
        fakeService.nextGenerateJson = validPlanJson

        val outcome = repo.generateMonthlyPlan(2, 2025)
        assertTrue("Expected ReadyForReview, got $outcome", outcome is MealGenerationOutcome.ReadyForReview)
        val review = (outcome as MealGenerationOutcome.ReadyForReview).review
        assertTrue("Expected valid plan, errors: ${review.validationResult.allErrorsForUi()}", review.validationResult.isValid)
        val planId = repo.saveReviewedPlan(review)
        assertEquals(28, db.mealPlanDao().getDaysForPlanSync(planId).size)

        // Generate Week 1 Grocery List & transfer to Bazar
        val groceryOutcome = repo.generateOrRefreshGroceryList(planId, weekNumber = 1, servings = 4)
        val groceryItems = db.groceryListDao().getItemsForListSync(groceryOutcome.list.id)
        assertTrue(groceryItems.isNotEmpty())

        val transferSummary = repo.executeBazarTransfer(
            groceryListId = groceryOutcome.list.id,
            bazarMonthKey = "2025-02",
            updateExistingQuantities = true
        )
        assertTrue(transferSummary.insertedCount + transferSummary.updatedCount > 0)
        val bazarAfter = db.itemDao().getItemsForMonthSync("2025-02")
        assertTrue(bazarAfter.size > 1)
    }

    @Test
    fun `migration 2 to 3 preserves existing bazar items and adds meal tables`() {
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val callback = object : SupportSQLiteOpenHelper.Callback(2) {
            override fun onCreate(sqDb: SupportSQLiteDatabase) {
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS months (monthKey TEXT NOT NULL PRIMARY KEY, budget REAL NOT NULL)")
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS categories (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, emoji TEXT NOT NULL, sortOrder INTEGER NOT NULL)")
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS items (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, monthKey TEXT NOT NULL, categoryId INTEGER NOT NULL, name TEXT NOT NULL, buyQty REAL NOT NULL, buyUnit TEXT NOT NULL, rate REAL NOT NULL, refQty REAL NOT NULL, refUnit TEXT NOT NULL, estimated REAL NOT NULL, actualPrice REAL, done INTEGER NOT NULL, disabled INTEGER NOT NULL, sortOrder INTEGER NOT NULL)")
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS extra_expenses (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, monthKey TEXT NOT NULL, title TEXT NOT NULL, amount REAL NOT NULL, date TEXT NOT NULL)")
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS item_purchases (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, itemId INTEGER NOT NULL, qty REAL NOT NULL, price REAL NOT NULL, date TEXT NOT NULL, note TEXT NOT NULL)")
                sqDb.execSQL("INSERT INTO months(monthKey, budget) VALUES('2026-12', 20000.0)")
            }
            override fun onUpgrade(sqDb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val v2Db = helper.writableDatabase
        AppDatabase.MIGRATION_2_3.migrate(v2Db)

        val cursor = v2Db.query("SELECT budget FROM months WHERE monthKey = '2026-12'")
        assertTrue(cursor.moveToFirst())
        assertEquals(20000.0, cursor.getDouble(0), 0.001)
        cursor.close()

        val mealCursor = v2Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='food_items'")
        assertTrue(mealCursor.moveToFirst())
        mealCursor.close()
        v2Db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `navigation drawer and AI config UI smoke test`() {
        var switchedTo: MealSubsection? = null
        composeRule.setContent {
            MyApplicationTheme {
                MealDrawerContent(
                    currentSection = AppSection.BAZAR,
                    currentMealSubsection = MealSubsection.DASHBOARD,
                    aiVerified = false,
                    onSelectBazar = {},
                    onSelectMealSubsection = { switchedTo = it }
                )
            }
        }
        composeRule.onNodeWithTag("drawer_bazar_section").assertIsDisplayed()
        composeRule.onNodeWithTag("drawer_meal_list").performScrollTo().performClick()
        assertEquals(MealSubsection.MEAL_LIST, switchedTo)
        composeRule.onNodeWithTag("drawer_meal_ai").performScrollTo().performClick()
        assertEquals(MealSubsection.AI_CONFIG, switchedTo)
    }

    @Test
    fun `AI config screen shows status card and triggers test connection button`() {
        var tested = false
        composeRule.setContent {
            MyApplicationTheme {
                AiConfigScreen(
                    aiUiState = AiConfigUiState(apiKeyInput = "test_key"),
                    aiConfig = null,
                    onApiKeyChange = {},
                    onModelSelect = {},
                    onFetchModels = {},
                    onTestConnection = { tested = true },
                    onSaveConfig = {}
                )
            }
        }
        composeRule.onNodeWithTag("ai_connection_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("test_connection_btn").performClick()
        assertTrue(tested)
    }

    @Test
    fun `flexible AI JSON parser resolves names objects and alias keys`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val sampleBreakfast = foods.first { it.foodType == FoodType.BREAKFAST_SHORT }
        val sampleVeg = foods.first { it.foodType == FoodType.VEGETABLE_FRY }
        val sampleFish = foods.first { it.containsFish }
        val sampleCurry = foods.first { it.foodType == FoodType.CURRY && it.isVegetarian }

        val quirkyJson = """
            {
              "days": [
                {
                  "date": "2026-12-01",
                  "mealType": "normal",
                  "breakfast": { "baseItem": "রুটি", "items": ["${sampleBreakfast.name}"] },
                  "lunch": {
                    "baseItem": "ভাত",
                    "vegetableIds": [{"id": ${sampleVeg.id}, "name": "${sampleVeg.name}"}],
                    "curryIds": ["${sampleFish.id}:${sampleFish.name}"],
                    "dalIncluded": true
                  },
                  "dinner": { "baseItem": "ভাত", "foodIds": ["${sampleCurry.name}"] }
                }
              ]
            }
        """.trimIndent()

        val parsed = MealJsonCodec.parseAiMonthlyJson(quirkyJson, foods)
        assertEquals(1, parsed.size)
        assertEquals(listOf(sampleBreakfast.id), parsed[0].breakfastItemIds)
        assertEquals(listOf(sampleVeg.id), parsed[0].lunchVegetableIds)
        assertEquals(listOf(sampleFish.id), parsed[0].lunchCurryIds)
        assertEquals(listOf(sampleCurry.id), parsed[0].dinnerItemIds)
    }

    @Test
    fun `broken rule AI plan shows warning and triggers keep or discard`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val categories = db.foodDao().getAllCategoriesSync()
        val parsed = MealJsonCodec.parseAiMonthlyJson(
            """{"days":[{"date":"2026-12-01","breakfast":{"foodItemIds":[]},"lunch":{"vegetableItemIds":[],"curryItemIds":[]},"dinner":{"foodItemIds":[]}}]}""",
            foods
        )
        val validation = MealPlanValidator.validatePlan(12, 2026, parsed, foods, categories)
        assertFalse(validation.isValid)

        var kept = false
        var discarded = false
        composeRule.setContent {
            MyApplicationTheme {
                MealPlanReviewDecisionCard(
                    review = PendingMealPlanReview(
                        month = 12,
                        year = 2026,
                        days = parsed,
                        validationResult = validation,
                        rawAiJson = "{}"
                    ),
                    isGenerating = false,
                    onKeepPlan = { kept = true },
                    onDiscardPlan = { discarded = true },
                    onRetryFixWithAi = {}
                )
            }
        }
        composeRule.onNodeWithTag("ai_review_decision_card").assertIsDisplayed()
        composeRule.onNodeWithTag("keep_ai_plan_btn").performClick()
        assertTrue(kept)
        composeRule.onNodeWithTag("discard_ai_plan_btn").performClick()
        assertTrue(discarded)
    }

    @Test
    fun `unchecked checklist items are excluded from AI prompt and FoodManagementScreen toggles checklist`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val categories = db.foodDao().getAllCategoriesSync()
        val allFoods = db.foodDao().getAllFoodItemsSync()
        val alooBhaji = allFoods.first { it.name == "আলু ভাজি" }
        db.foodDao().updateFoodItem(alooBhaji.copy(isActive = false))

        val activeOnly = db.foodDao().getAllFoodItemsSync().filter { it.isActive }
        val prompt = MealPlanPromptBuilder.buildMonthlyPrompt(12, 2026, categories, activeOnly)
        assertFalse("Unchecked item must not appear in AI catalog", "${alooBhaji.id}:${alooBhaji.name}" in prompt)
        assertTrue("Prompt must not require রুটি", "baseItem=\"রুটি\"" !in prompt)

        var toggledItem: FoodItemEntity? = null
        composeRule.setContent {
            MyApplicationTheme {
                FoodManagementScreen(
                    categories = categories,
                    foods = allFoods,
                    recipeIngredients = emptyList(),
                    onAddCategory = { _, _, _ -> },
                    onRenameCategory = { _, _, _ -> },
                    onDeleteCategory = {},
                    onAddFood = {},
                    onUpdateFood = {},
                    onDeleteFood = {},
                    onToggleFoodActive = { toggledItem = it },
                    onAddIngredientToFood = { _, _, _, _, _ -> },
                    onUpdateIngredient = { _, _, _, _, _ -> },
                    onDeleteIngredient = {}
                )
            }
        }
        composeRule.onNodeWithTag("food_filter_toggle_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("food_section_breakfast").performClick()
        composeRule.onNodeWithTag("food_checklist_list").performScrollToIndex(2)
        composeRule.onNodeWithTag("food_check_${alooBhaji.id}").performScrollTo().performClick()
        assertEquals(alooBhaji.id, toggledItem?.id)
    }

    @Test
    fun `single day regeneration passes full current meal list to AI and updates only target day`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val categories = db.foodDao().getAllCategoriesSync()
        val fakeService = FakeGeminiService()
        val repo = MealRepository(
            db = db,
            cryptoHelper = cryptoHelper,
            geminiClient = GeminiClient(fakeService)
        )

        // Verify AI config in DB so repository calls succeed
        repo.testConnection("valid-test-key-1234", "gemini-2.5-flash")

        val baseJson = buildValidPlanJsonFromSeeded(foods, 12, 2026)
        val baseDays = MealJsonCodec.parseAiMonthlyJson(baseJson, foods)

        // Make 2026-12-04 have ডিম ডাল and break 2026-12-06 by forcing dalIncluded = true consecutively after 2026-12-05 (bhorta day has dalIncluded = true)
        val day6Orig = baseDays.first { it.date == "2026-12-06" }
        val brokenDay6 = day6Orig.copy(lunchDalIncluded = true)
        val brokenDays = baseDays.map { if (it.date == "2026-12-06") brokenDay6 else it }
        val brokenValidation = MealPlanValidator.validatePlan(12, 2026, brokenDays, foods, categories)
        assertTrue(
            "Expected 2026-12-06 to violate consecutive dal rule",
            brokenValidation.dayErrors["2026-12-06"].orEmpty().isNotEmpty()
        )

        val review = PendingMealPlanReview(
            month = 12,
            year = 2026,
            days = brokenDays,
            validationResult = brokenValidation,
            rawAiJson = baseJson
        )

        // Fake AI returns single-day JSON fixing 2026-12-06 (removing dalIncluded)
        val fixedDay6Json = JSONObject().apply {
            put("date", "2026-12-06")
            put("dayName", day6Orig.dayName)
            put("mealType", "normal")
            put("breakfast", JSONObject().put("foodItemIds", JSONArray(day6Orig.breakfastItemIds)))
            put(
                "lunch",
                JSONObject().apply {
                    put("vegetableItemIds", JSONArray(day6Orig.lunchVegetableIds))
                    put("curryItemIds", JSONArray(day6Orig.lunchCurryIds))
                    put("bhortaItemIds", JSONArray())
                    put("dalIncluded", false)
                    put("saladItemIds", JSONArray())
                    put("extraItemIds", JSONArray())
                }
            )
            put("dinner", JSONObject().put("foodItemIds", JSONArray()))
        }.toString()
        fakeService.nextGenerateJson = fixedDay6Json

        val outcome = repo.regenerateSingleDayInReview(review, "2026-12-06")
        assertTrue(outcome is MealGenerationOutcome.ReadyForReview)
        val updatedReview = (outcome as MealGenerationOutcome.ReadyForReview).review

        // Verify full list + markers were sent in AI prompt
        val sentPrompt = fakeService.lastPrompt.orEmpty()
        assertTrue("Prompt should include FULL CURRENT MEAL LIST", "FULL CURRENT MEAL LIST" in sentPrompt)
        assertTrue("Prompt should tag target day", "2026-12-06" in sentPrompt && "[TARGET DAY TO REGENERATE]" in sentPrompt)
        assertTrue("Prompt should include previous and next days", "2026-12-05" in sentPrompt && "2026-12-07" in sentPrompt)

        // Verify ONLY 2026-12-06 was updated and now has zero errors
        assertEquals(brokenDays.size, updatedReview.days.size)
        assertEquals(false, updatedReview.days.first { it.date == "2026-12-06" }.lunchDalIncluded)
        assertTrue(updatedReview.validationResult.dayErrors["2026-12-06"].isNullOrEmpty())
        brokenDays.filter { it.date != "2026-12-06" }.forEach { orig ->
            assertEquals(orig, updatedReview.days.first { it.date == orig.date })
        }
    }

    @Test
    fun `ParsedDayPreviewCard shows regenerate button only when day has rule violation and handles click`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val foodMap = foods.associateBy { it.id }
        val sampleDay = ParsedDayPlan(
            date = "2026-12-05",
            dayName = "Saturday",
            weekNumber = 1,
            mealType = "normal",
            breakfastBaseItem = "",
            breakfastItemIds = listOf(foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id),
            lunchBaseItem = "",
            lunchVegetableIds = listOf(foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id),
            lunchCurryIds = listOf(foods.first { it.containsFish }.id),
            lunchBhortaIds = emptyList(),
            lunchDalIncluded = true,
            lunchSaladIds = emptyList(),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "",
            dinnerItemIds = emptyList()
        )

        var regenerateClicked = false
        composeRule.setContent {
            MyApplicationTheme {
                ParsedDayPreviewCard(
                    day = sampleDay,
                    dayErrors = listOf("আগের দিনের ডাল আজ পুনরাবৃত্তি হয়েছে।"),
                    foodMap = foodMap,
                    onRegenerateDay = { regenerateClicked = true }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("নিয়ম ভঙ্গ").assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_day_btn_2026-12-05").assertIsDisplayed().performClick()
        assertTrue(regenerateClicked)
    }

    @Test
    fun `ParsedDayPreviewCard hides regenerate button when day is valid`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val foodMap = foods.associateBy { it.id }
        val sampleDay = ParsedDayPlan(
            date = "2026-12-04",
            dayName = "Friday",
            weekNumber = 1,
            mealType = "normal",
            breakfastBaseItem = "",
            breakfastItemIds = listOf(foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id),
            lunchBaseItem = "",
            lunchVegetableIds = listOf(foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id),
            lunchCurryIds = listOf(foods.first { it.containsFish }.id),
            lunchBhortaIds = emptyList(),
            lunchDalIncluded = false,
            lunchSaladIds = emptyList(),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "",
            dinnerItemIds = emptyList()
        )

        composeRule.setContent {
            MyApplicationTheme {
                ParsedDayPreviewCard(
                    day = sampleDay,
                    dayErrors = emptyList(),
                    foodMap = foodMap,
                    onRegenerateDay = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("নিয়ম সঠিক").assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_day_btn_2026-12-04").assertDoesNotExist()
    }

    @Test
    fun `single day regeneration retries automatically when AI returns identical items and surfaces API errors`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val categories = db.foodDao().getAllCategoriesSync()
        val fakeService = FakeGeminiService()
        val repo = MealRepository(
            db = db,
            cryptoHelper = cryptoHelper,
            geminiClient = GeminiClient(fakeService)
        )

        repo.testConnection("valid-test-key-1234", "gemini-2.5-flash")

        val baseJson = buildValidPlanJsonFromSeeded(foods, 12, 2026)
        val baseDays = MealJsonCodec.parseAiMonthlyJson(baseJson, foods)
        val day6Orig = baseDays.first { it.date == "2026-12-06" }
        val brokenDay6 = day6Orig.copy(lunchDalIncluded = true)
        val brokenDays = baseDays.map { if (it.date == "2026-12-06") brokenDay6 else it }
        val brokenValidation = MealPlanValidator.validatePlan(12, 2026, brokenDays, foods, categories)
        val review = PendingMealPlanReview(
            month = 12,
            year = 2026,
            days = brokenDays,
            validationResult = brokenValidation,
            rawAiJson = baseJson
        )

        fun day6Json(dal: Boolean): String = JSONObject().apply {
            put("date", "2026-12-06")
            put("dayName", day6Orig.dayName)
            put("mealType", "normal")
            put("breakfast", JSONObject().put("foodItemIds", JSONArray(day6Orig.breakfastItemIds)))
            put(
                "lunch",
                JSONObject().apply {
                    put("vegetableItemIds", JSONArray(day6Orig.lunchVegetableIds))
                    put("curryItemIds", JSONArray(day6Orig.lunchCurryIds))
                    put("bhortaItemIds", JSONArray())
                    put("dalIncluded", dal)
                    put("saladItemIds", JSONArray())
                    put("extraItemIds", JSONArray())
                }
            )
            put("dinner", JSONObject().put("foodItemIds", JSONArray()))
        }.toString()

        // Attempt 1 returns identical broken items (dal=true); Attempt 2 fixes it (dal=false)
        fakeService.responseQueue.addAll(listOf(day6Json(true), day6Json(false)))
        val retried = repo.regenerateSingleDayInReview(review, "2026-12-06")
        assertTrue(retried is MealGenerationOutcome.ReadyForReview)
        val retriedReview = (retried as MealGenerationOutcome.ReadyForReview).review
        assertTrue(retriedReview.lastSingleDayItemsChanged)
        assertTrue(retriedReview.validationResult.dayErrors["2026-12-06"].isNullOrEmpty())
        assertTrue(fakeService.lastPrompt.orEmpty().contains("EXACT SAME food IDs"))

        // If AI returns identical items both times, lastSingleDayItemsChanged is false
        fakeService.responseQueue.addAll(listOf(day6Json(true), day6Json(true)))
        val unchangedOutcome = repo.regenerateSingleDayInReview(review, "2026-12-06")
        assertTrue(unchangedOutcome is MealGenerationOutcome.ReadyForReview)
        assertFalse((unchangedOutcome as MealGenerationOutcome.ReadyForReview).review.lastSingleDayItemsChanged)

        // If HTTP 429 API error occurs, returns ApiError clearly
        fakeService.nextHttpCode = 429
        val apiErrorOutcome = repo.regenerateSingleDayInReview(review, "2026-12-06")
        assertTrue(apiErrorOutcome is MealGenerationOutcome.ApiError)
        assertTrue((apiErrorOutcome as MealGenerationOutcome.ApiError).message.contains("429"))
    }

    @Test
    fun `ParsedDayPreviewCard shows inline feedback banner for API or AI status`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val foodMap = foods.associateBy { it.id }
        val sampleDay = ParsedDayPlan(
            date = "2026-12-05",
            dayName = "Saturday",
            weekNumber = 1,
            mealType = "normal",
            breakfastBaseItem = "",
            breakfastItemIds = listOf(foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id),
            lunchBaseItem = "",
            lunchVegetableIds = listOf(foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id),
            lunchCurryIds = listOf(foods.first { it.containsFish }.id),
            lunchBhortaIds = emptyList(),
            lunchDalIncluded = true,
            lunchSaladIds = emptyList(),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "",
            dinnerItemIds = emptyList()
        )

        var dismissed = false
        composeRule.setContent {
            MyApplicationTheme {
                ParsedDayPreviewCard(
                    day = sampleDay,
                    dayErrors = listOf("আগের দিনের ডাল আজ পুনরাবৃত্তি হয়েছে।"),
                    foodMap = foodMap,
                    dayFeedbackMessage = "API ত্রুটি: কোটা শেষ (HTTP 429)",
                    dayFeedbackIsError = true,
                    dayFeedbackRawResponse = "{\"error\":429}",
                    onDismissFeedback = { dismissed = true },
                    onRegenerateDay = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_feedback_2026-12-05").assertIsDisplayed()
        composeRule.onNodeWithText("API ত্রুটি: কোটা শেষ (HTTP 429)").assertIsDisplayed()
        composeRule.onNodeWithText("বন্ধ").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun `migration 3 to 4 adds itemCode curry_fish_mappings and offline_meal_plan_cache`() {
        val dbName = "migration34_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val callback = object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(sqDb: SupportSQLiteDatabase) {
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS `food_categories` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `categoryType` TEXT NOT NULL, `mealSlot` TEXT NOT NULL, `sortOrder` INTEGER NOT NULL, `isActive` INTEGER NOT NULL)")
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS `food_items` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `categoryId` INTEGER NOT NULL, `foodType` TEXT NOT NULL, `isVegetarian` INTEGER NOT NULL, `containsFish` INTEGER NOT NULL, `containsMeat` INTEGER NOT NULL, `containsEgg` INTEGER NOT NULL, `isBhorta` INTEGER NOT NULL, `isDal` INTEGER NOT NULL, `isSkinFry` INTEGER NOT NULL, `isActive` INTEGER NOT NULL)")
                sqDb.execSQL("INSERT INTO `food_categories` VALUES(1, 'সকালের খাবার', '', 'BREAKFAST_NORMAL', 'BREAKFAST', 1, 1)")
                sqDb.execSQL("INSERT INTO `food_items` VALUES(1, 'ডিম ভাজি', 1, 'BREAKFAST_SHORT', 0, 0, 0, 1, 0, 0, 0, 1)")
            }
            override fun onUpgrade(sqDb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val v3Db = helper.writableDatabase
        AppDatabase.MIGRATION_3_4.migrate(v3Db)

        val itemCursor = v3Db.query("SELECT name, itemCode FROM food_items WHERE id = 1")
        assertTrue(itemCursor.moveToFirst())
        assertEquals("ডিম ভাজি", itemCursor.getString(0))
        assertEquals("", itemCursor.getString(1))
        itemCursor.close()

        val mapCursor = v3Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='curry_fish_mappings'")
        assertTrue(mapCursor.moveToFirst())
        mapCursor.close()

        val cacheCursor = v3Db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='offline_meal_plan_cache'")
        assertTrue(cacheCursor.moveToFirst())
        cacheCursor.close()

        v3Db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `offline repository generation caching exporting mapping and saving to monthly plan with grocery works`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val repo = MealRepository(db, cryptoHelper)

        // Bulk unselect -> reselect all
        repo.setAllFoodsActive(false)
        assertTrue(db.foodDao().getAllFoodItemsSync().none { it.isActive })
        repo.setAllFoodsActive(true)
        assertEquals(85, db.foodDao().getAllFoodItemsSync().count { it.isActive })

        // Persist curry-fish mapping for C01 -> FI13 only
        val foods = db.foodDao().getAllFoodItemsSync()
        val c01 = foods.first { it.itemCode == "C01" }
        val fi13 = foods.first { it.itemCode == "FI13" }
        repo.updateCurryFishMapping(c01.id, setOf(fi13.id))
        val mappingMap = repo.getCurryFishMappingMapSync()
        assertEquals(setOf(fi13.id), mappingMap[c01.id])

        // Generate 28-day offline plan for 2025-02 & verify cached reload
        val settings = com.example.meal.domain.offline.OfflineMealPlanSettings(
            planType = com.example.meal.domain.offline.OfflinePlanType.MONTH,
            monthKey = "2025-02",
            weekStartDate = "2025-02-01",
            customStartDate = "2025-02-01",
            customDays = 28,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        )
        val outcome = repo.generateOfflinePlan(settings)
        assertTrue("Expected offline success, got $outcome", outcome is com.example.meal.domain.offline.OfflineGenerationOutcome.Success)
        val success = outcome as com.example.meal.domain.offline.OfflineGenerationOutcome.Success
        assertEquals(28, success.plan.size)
        assertTrue(success.report.isValid)

        // Verify JSON & CSV exports
        val jsonText = com.example.meal.domain.offline.OfflineMealExporter.toJson(success.plan)
        val arr = JSONArray(jsonText)
        assertEquals(28, arr.length())
        assertTrue(arr.getJSONObject(0).has("dayType"))
        assertTrue(arr.getJSONObject(0).has("lunchCombo"))

        val csvText = com.example.meal.domain.offline.OfflineMealExporter.toCsv(success.plan)
        assertTrue("CSV must start with UTF-8 BOM", csvText.startsWith("\uFEFF"))
        assertTrue(csvText.contains("Date"))

        // Verify cache persists & decodes back identically
        val cached = repo.loadCachedOfflinePlan()
        assertNotNull(cached)
        assertEquals(28, cached?.plan?.size)
        assertEquals(success.plan.map { it.date }, cached?.plan?.map { it.date })

        // Save to Monthly Plan -> verify saved & Grocery list works without doubling Dal
        val targetMonthYear = repo.saveOfflinePlanToMonth(success.plan)
        assertEquals(2 to 2025, targetMonthYear)
        val savedPlanEntity = db.mealPlanDao().getMealPlanForMonthSync(2, 2025)!!
        assertEquals(28, db.mealPlanDao().getDaysForPlanSync(savedPlanEntity.id).size)
        val groceryOutcome = repo.generateOrRefreshGroceryList(savedPlanEntity.id, weekNumber = 1, servings = 4)
        assertTrue(db.groceryListDao().getItemsForListSync(groceryOutcome.list.id).isNotEmpty())
    }

    @Test
    fun `CurryFishMappingSection expands toggles select all select none and dims inactive fish`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val allFoods = db.foodDao().getAllFoodItemsSync()
        val curries = allFoods.filter { it.itemCode.startsWith("C") }.take(3)
        val fishes = allFoods.filter { it.itemCode.startsWith("FI") }.mapIndexed { idx, fish ->
            if (idx == 0) fish.copy(isActive = false) else fish
        }
        val c01 = curries.first { it.itemCode == "C01" }
        var lastUpdated: Set<Long>? = null
        var expandedIds = setOf(c01.id)

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.meal.ui.CurryFishMappingSection(
                        curries = curries,
                        fishes = fishes,
                        curryFishMappings = emptyMap(),
                        expandedCurryIds = expandedIds,
                        onToggleExpand = { id ->
                            expandedIds = if (id in expandedIds) expandedIds - id else expandedIds + id
                        },
                        onUpdateMapping = { _, next -> lastUpdated = next }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("তালিকায় আনচেক").assertIsDisplayed()
        composeRule.onNodeWithTag("mapping_select_none_${c01.id}").performScrollTo().performClick()
        assertEquals(emptySet<Long>(), lastUpdated)
        composeRule.onNodeWithTag("mapping_select_all_${c01.id}").performScrollTo().performClick()
        assertEquals(fishes.map { it.id }.toSet(), lastUpdated)
    }

    @Test
    fun `OfflineMealPlanSection renders controls week switcher and validation report`() = runTest {
        val offlineFoods = OfflineMealPlannerTest.seedAll85OfflineFoods()
        val success = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(1)).generateForDates(
            dates = MealCalendarHelper.allDatesInMonth(12, 2026),
            allFoods = offlineFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        ) as com.example.meal.domain.offline.OfflineGenerationOutcome.Success

        var generateClicked = false
        var selectedWeek = 2
        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.meal.ui.OfflineMealPlanSection(
                        selectedFoodCount = 85,
                        settings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                        state = com.example.meal.ui.OfflinePlannerUiState(
                            plan = success.plan,
                            report = success.report,
                            selectedWeekIndex = selectedWeek
                        ),
                        onUpdateSettings = {},
                        onGenerate = { generateClicked = true },
                        onCancelGeneration = {},
                        onRevalidate = {},
                        onReset = {},
                        onSelectWeekIndex = { selectedWeek = it },
                        onSaveToMonthlyPlan = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_generate_btn").performScrollTo().performClick()
        assertTrue(generateClicked)
        composeRule.onNodeWithTag("offline_color_legend").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[7].date}").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_validation_report").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_export_json_btn").performScrollTo()

        // Toggle open to view legend, week switcher, and day cards
        composeRule.onNodeWithTag("offline_meal_list_toggle_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[7].date}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("offline_color_legend").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("offline_week_tab_2").performScrollTo().assertIsDisplayed().performClick()
        assertEquals(2, selectedWeek)

        // Toggle again to collapse meal list
        composeRule.onNodeWithTag("offline_meal_list_toggle_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_color_legend").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[7].date}").assertDoesNotExist()

        // Toggle open to view validation report and toggle again to hide
        composeRule.onNodeWithTag("offline_validation_toggle_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_validation_report").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("offline_validation_toggle_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_validation_report").assertDoesNotExist()
    }

    @Test
    fun `MealPlanScreen shows planner options without inline list cards and links to MealList`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val offlineFoods = OfflineMealPlannerTest.seedAll85OfflineFoods()
        val success = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(1)).generateForDates(
            dates = MealCalendarHelper.allDatesInMonth(12, 2026),
            allFoods = offlineFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        ) as com.example.meal.domain.offline.OfflineGenerationOutcome.Success

        var navigatedTab: MealListTab? = null
        composeRule.setContent {
            MyApplicationTheme {
                MealPlanScreen(
                    selectedMonth = 12,
                    selectedYear = 2026,
                    allSavedPlans = emptyList(),
                    currentPlan = null,
                    planDays = emptyList(),
                    foods = foods,
                    aiConfig = null,
                    generationState = MealGenerationUiState(),
                    offlineSettings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                    offlineState = OfflinePlannerUiState(
                        plan = success.plan,
                        report = success.report,
                        selectedWeekIndex = 1
                    ),
                    initialPlannerMode = MealPlannerMode.OFFLINE,
                    onSelectMonthYear = { _, _ -> },
                    onGenerateMonthlyPlan = {},
                    onDeletePlan = {},
                    onKeepPendingPlan = {},
                    onDiscardPendingPlan = {},
                    onRetryFixPendingPlan = {},
                    onClearMessages = {},
                    onNavigateToAiConfig = {},
                    onNavigateToMealList = { navigatedTab = it }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_generate_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[0].date}").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_validation_report").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_view_meal_list_btn").performScrollTo().performClick()
        assertEquals(MealListTab.OFFLINE, navigatedTab)
    }

    @Test
    fun `MealListScreen displays offline and saved monthly meal list tabs independently`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val categories = db.foodDao().getAllCategoriesSync()
        val offlineFoods = OfflineMealPlannerTest.seedAll85OfflineFoods()
        val success = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(1)).generateForDates(
            dates = MealCalendarHelper.allDatesInMonth(12, 2026),
            allFoods = offlineFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        ) as com.example.meal.domain.offline.OfflineGenerationOutcome.Success

        var activeTab = MealListTab.OFFLINE
        val sampleSavedDay = com.example.meal.data.model.MealPlanDayEntity(
            id = 10L,
            mealPlanId = 1L,
            date = "2025-02-01",
            dayName = "Saturday",
            weekNumber = 1,
            breakfastBaseItem = "",
            breakfastItemIdsJson = "[${foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id}]",
            breakfastLocked = false,
            lunchBaseItem = "",
            lunchVegetableIdsJson = "[${foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id}]",
            lunchCurryIdsJson = "[${foods.first { it.foodType == FoodType.FISH }.id}]",
            lunchBhortaIdsJson = "[]",
            lunchDalIncluded = false,
            lunchSaladIdsJson = "[]",
            lunchExtraIdsJson = "[]",
            lunchLocked = false,
            dinnerBaseItem = "",
            dinnerItemIdsJson = "[]",
            dinnerLocked = false,
            mealType = "normal",
            validationStatus = com.example.meal.data.model.DayValidationStatus.VALID,
            validationErrorsJson = "[]"
        )

        composeRule.setContent {
            val tabState = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(activeTab) }
            MyApplicationTheme {
                MealListScreen(
                    activeTab = tabState.value,
                    onSelectTab = {
                        activeTab = it
                        tabState.value = it
                    },
                    selectedMonth = 2,
                    selectedYear = 2025,
                    allSavedPlans = emptyList(),
                    currentPlan = null,
                    planDays = listOf(sampleSavedDay),
                    categories = categories,
                    foods = foods,
                    aiConfig = null,
                    generationState = MealGenerationUiState(),
                    offlineSettings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                    offlineState = OfflinePlannerUiState(
                        plan = success.plan,
                        report = success.report,
                        selectedWeekIndex = 1
                    ),
                    onSelectMonthYear = { _, _ -> },
                    onRegenerateWeek = {},
                    onUpdateDayManual = {},
                    onDeletePlan = {},
                    onRegenerateSavedDay = {},
                    onClearMessages = {},
                    onOpenGroceryForWeek = {},
                    onRevalidateOfflinePlan = {},
                    onResetOfflinePlan = {},
                    onSelectOfflineWeek = {},
                    onSaveOfflinePlanToMonthlyDb = {},
                    onOpenPlanner = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[0].date}").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_meal_list_toggle_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("offline_day_card_${success.plan[0].date}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("meal_list_tab_saved").performClick()
        assertEquals(MealListTab.SAVED_MONTHLY, activeTab)
        composeRule.onNodeWithTag("meal_weekly_view_tab").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("saved_meal_day_card_2025-02-01").performScrollTo().assertIsDisplayed()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `MealViewModel auto navigates to MealList on valid plans and stays for review on broken AI plan`() = kotlinx.coroutines.runBlocking {
        Dispatchers.setMain(kotlinx.coroutines.test.UnconfinedTestDispatcher())
        try {
            MealDatabaseSeeder.ensureSeeded(db)
            val app = ApplicationProvider.getApplicationContext<android.app.Application>()
            val fakeService = FakeGeminiService()
            val vm = MealViewModel(app, customDb = db, customGeminiClient = GeminiClient(fakeService))

            // 1. Offline valid generation emits MealListTab.OFFLINE
            val offlineEvent = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { vm.navigateToMealListEvents.first() }
            vm.generateOfflineMealPlan(
                com.example.data.preferences.OfflineGeneratorSettings(
                    planType = com.example.meal.domain.offline.OfflinePlanType.MONTH.name,
                    monthKey = "2025-02",
                    dalMin = 2,
                    saladProb = 0.4,
                    maxAttempts = 500
                )
            )
            assertEquals(MealListTab.OFFLINE, kotlinx.coroutines.withTimeout(10_000) { offlineEvent.await() })

            // 2. Verify AI config
            fakeService.nextHttpCode = 200
            fakeService.nextGenerateJson = "{\"ok\": true}"
            vm.repository.testConnection("VALID_KEY_1234", "gemini-2.5-flash")
            vm.setMonthYear(2, 2025)

            // 3. Invalid AI response keeps pendingReview for decision (does NOT auto-navigate or save)
            fakeService.nextGenerateJson = """{"days":[{"date":"2025-02-01","breakfast":{"foodItemIds":[]},"lunch":{"vegetableItemIds":[],"curryItemIds":[]},"dinner":{"foodItemIds":[]}}]}"""
            vm.generateMonthlyPlan(preserveLocked = false)
            val brokenState = kotlinx.coroutines.withTimeout(10_000) {
                vm.generationState.first { !it.isGenerating && (it.pendingReview != null || it.errorMessage != null) }
            }
            assertNotNull("Expected pendingReview, got error=${brokenState.errorMessage}", brokenState.pendingReview)
            assertEquals(null, db.mealPlanDao().getMealPlanForMonthSync(2, 2025))

            // 4. Keeping pending plan manually emits MealListTab.SAVED_MONTHLY
            val keepEvent = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { vm.navigateToMealListEvents.first() }
            vm.keepPendingPlan()
            assertEquals(MealListTab.SAVED_MONTHLY, kotlinx.coroutines.withTimeout(10_000) { keepEvent.await() })

            // 5. Valid AI response auto-saves and emits MealListTab.SAVED_MONTHLY without pendingReview
            val foods = db.foodDao().getAllFoodItemsSync()
            fakeService.nextGenerateJson = buildValidPlanJsonFromSeeded(foods, 2, 2025)
            val validAiEvent = async(start = kotlinx.coroutines.CoroutineStart.UNDISPATCHED) { vm.navigateToMealListEvents.first() }
            vm.generateMonthlyPlan(preserveLocked = false)
            assertEquals(MealListTab.SAVED_MONTHLY, kotlinx.coroutines.withTimeout(10_000) { validAiEvent.await() })
            assertEquals(null, vm.generationState.value.pendingReview)
            val savedPlan = db.mealPlanDao().getMealPlanForMonthSync(2, 2025)
            assertNotNull(savedPlan)
            assertEquals(28, db.mealPlanDao().getDaysForPlanSync(savedPlan!!.id).size)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `master ingredient CRUD adds updates and deletes ingredients cleanly`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val repo = MealRepository(db, cryptoHelper)

        assertTrue(repo.addMasterIngredient("গোলমরিচ গুঁড়া", "মসলা", "গ্রাম"))
        val added = db.foodDao().getAllIngredientsSync().firstOrNull { it.name == "গোলমরিচ গুঁড়া" }
        assertNotNull(added)
        assertEquals("মসলা", added!!.category)
        assertEquals("গ্রাম", added.defaultUnit)

        assertTrue(repo.updateMasterIngredient(added.copy(name = "কালো গোলমরিচ", defaultUnit = "প্যাকেট")))
        val updated = db.foodDao().getAllIngredientsSync().firstOrNull { it.id == added.id }
        assertEquals("কালো গোলমরিচ", updated?.name)
        assertEquals("প্যাকেট", updated?.defaultUnit)

        repo.deleteMasterIngredient(updated!!)
        assertEquals(null, db.foodDao().getAllIngredientsSync().firstOrNull { it.id == added.id })
    }

    @Test
    fun `FoodManagementScreen switches between checklist mapping and ingredients subsections`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val categories = db.foodDao().getAllCategoriesSync()
        val foods = db.foodDao().getAllFoodItemsSync()
        val ingredients = db.foodDao().getAllIngredientsSync()
        val recipes = db.foodDao().getAllRecipeIngredientsSync()

        composeRule.setContent {
            MyApplicationTheme {
                FoodManagementScreen(
                    categories = categories,
                    foods = foods,
                    recipeIngredients = recipes,
                    ingredients = ingredients,
                    onAddCategory = { _, _, _ -> },
                    onRenameCategory = { _, _, _ -> },
                    onDeleteCategory = {},
                    onAddFood = {},
                    onUpdateFood = {},
                    onDeleteFood = {},
                    onToggleFoodActive = {},
                    onAddIngredientToFood = { _, _, _, _, _ -> },
                    onUpdateIngredient = { _, _, _, _, _ -> },
                    onDeleteIngredient = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Checklist subsection visible by default; mapping & ingredient tabs hidden
        composeRule.onNodeWithTag("food_subtab_checklist").assertIsDisplayed()
        composeRule.onNodeWithTag("food_filter_toggle_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checklist_select_all_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("mapping_search_input").assertDoesNotExist()
        composeRule.onNodeWithTag("add_master_ingredient_btn").assertDoesNotExist()

        // 2. Switch to Mapping subsection
        composeRule.onNodeWithTag("food_subtab_mapping").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("mapping_search_input").assertIsDisplayed()
        val sampleCurry = foods.first { it.foodType == FoodType.CURRY }
        composeRule.onNodeWithTag("mapping_curry_header_${sampleCurry.id}").performScrollTo().assertIsDisplayed()

        // 3. Switch to Ingredients List subsection
        composeRule.onNodeWithTag("food_subtab_ingredients").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("ingredient_search_input").assertIsDisplayed()
        composeRule.onNodeWithTag("add_master_ingredient_btn").assertIsDisplayed()
        val firstIng = ingredients.first()
        composeRule.onNodeWithTag("master_ingredient_card_${firstIng.id}").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `RecipeIngredientEditorSheet picks ingredient via category and name dropdowns without redundant chip list`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val ingredients = db.foodDao().getAllIngredientsSync()
        val targetFood = foods.first()
        val fishCat = CategoryEntity(id = 1L, name = "মাছ", emoji = "🐟", sortOrder = 1)
        val vegCat = CategoryEntity(id = 2L, name = "শাকসবজি", emoji = "🥬", sortOrder = 2)
        val bazarCategories = listOf(fishCat, vegCat)
        val bazarItems = listOf(
            ItemEntity(id = 101L, monthKey = "2026-12", categoryId = fishCat.id, name = "রুই মাছ", buyQty = 1.0, buyUnit = "কেজি", rate = 300.0, refQty = 1.0, refUnit = "কেজি", estimated = 300.0, actualPrice = null, done = false, disabled = false, sortOrder = 1),
            ItemEntity(id = 102L, monthKey = "2026-12", categoryId = fishCat.id, name = "টাকি", buyQty = 1.0, buyUnit = "কেজি", rate = 250.0, refQty = 1.0, refUnit = "কেজি", estimated = 250.0, actualPrice = null, done = false, disabled = false, sortOrder = 2),
            ItemEntity(id = 103L, monthKey = "2026-12", categoryId = vegCat.id, name = "আলু", buyQty = 5.0, buyUnit = "কেজি", rate = 30.0, refQty = 1.0, refUnit = "কেজি", estimated = 150.0, actualPrice = null, done = false, disabled = false, sortOrder = 3)
        )

        var addedArgs: List<String>? = null
        composeRule.setContent {
            MyApplicationTheme {
                com.example.meal.ui.RecipeIngredientEditorSheet(
                    foodItem = targetFood,
                    recipeIngredients = emptyList(),
                    availableIngredients = ingredients,
                    bazarCategories = bazarCategories,
                    bazarItems = bazarItems,
                    onDismiss = {},
                    onAddIngredient = { name, cat, _, unit ->
                        addedArgs = listOf(name, cat, unit)
                    },
                    onUpdateIngredient = { _, _, _, _ -> },
                    onDeleteIngredient = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recipe_ing_picker_search").assertDoesNotExist()
        composeRule.onNodeWithTag("recipe_ing_picker_list").assertDoesNotExist()
        composeRule.onNodeWithTag("recipe_ing_category_dropdown").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("recipe_ing_name_dropdown").performScrollTo().assertIsDisplayed()

        // Switch category from শাকসবজি to মাছ
        composeRule.onAllNodes(hasText("শাকসবজি") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("মাছ") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()

        // Open name dropdown and select টাকি
        composeRule.onAllNodes(hasText("রুই মাছ") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("টাকি") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("recipe_ing_add_btn").performScrollTo().performClick()

        assertNotNull(addedArgs)
        assertEquals(listOf("টাকি", "মাছ", "কেজি"), addedArgs)
    }

    @Test
    fun `IngredientManagementSection loads categories dynamically from Bazar categories`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val ingredients = db.foodDao().getAllIngredientsSync()
        val recipes = db.foodDao().getAllRecipeIngredientsSync()
        val customBazarCategories = listOf(
            CategoryEntity(id = 1L, name = "মাছ", emoji = "🐟", sortOrder = 1),
            CategoryEntity(id = 2L, name = "ডিম ও সবজি", emoji = "🥚", sortOrder = 2),
            CategoryEntity(id = 3L, name = "বেকারি ও কাস্টম", emoji = "🥐", sortOrder = 3)
        )

        composeRule.setContent {
            MyApplicationTheme {
                com.example.meal.ui.IngredientManagementSection(
                    ingredients = ingredients,
                    recipeIngredients = recipes,
                    bazarCategories = customBazarCategories,
                    onAddIngredient = { _, _, _ -> },
                    onUpdateIngredient = {},
                    onDeleteIngredient = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("ingredient_category_chip_সব").assertIsDisplayed()
        composeRule.onNodeWithTag("ingredient_category_chip_মাছ").assertIsDisplayed()
        composeRule.onNodeWithTag("ingredient_category_chip_বেকারি ও কাস্টম").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("ingredient_category_chip_সবজি ও শাক").assertDoesNotExist()
        composeRule.onNodeWithTag("ingredient_category_chip_মাছ ও মাংস").assertDoesNotExist()
    }

    @Test
    fun `IngredientManagementSection shows only Bazar items and adds new ingredient via strict dropdown`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val ingredients = db.foodDao().getAllIngredientsSync().filterNot { it.name == "টাকি" }
        val recipes = db.foodDao().getAllRecipeIngredientsSync()
        val fishCat = CategoryEntity(id = 1L, name = "মাছ", emoji = "🐟", sortOrder = 1)
        val vegCat = CategoryEntity(id = 2L, name = "শাকসবজি", emoji = "🥬", sortOrder = 2)
        val bazarCategories = listOf(fishCat, vegCat)
        val bazarItems = listOf(
            ItemEntity(id = 101L, monthKey = "2026-12", categoryId = fishCat.id, name = "রুই মাছ", buyQty = 1.0, buyUnit = "কেজি", rate = 300.0, refQty = 1.0, refUnit = "কেজি", estimated = 300.0, actualPrice = null, done = false, disabled = false, sortOrder = 1),
            ItemEntity(id = 102L, monthKey = "2026-12", categoryId = fishCat.id, name = "টাকি", buyQty = 1.0, buyUnit = "কেজি", rate = 250.0, refQty = 1.0, refUnit = "কেজি", estimated = 250.0, actualPrice = null, done = false, disabled = false, sortOrder = 2),
            ItemEntity(id = 103L, monthKey = "2026-12", categoryId = vegCat.id, name = "আলু", buyQty = 5.0, buyUnit = "কেজি", rate = 30.0, refQty = 1.0, refUnit = "কেজি", estimated = 150.0, actualPrice = null, done = false, disabled = false, sortOrder = 3)
        )

        val ruiIng = ingredients.first { it.name == "রুই মাছ" && it.category == "মাছ" }
        val nonBazarEggplant = ingredients.first { it.name == "বেগুন" }
        var addedTriple: Triple<String, String, String>? = null

        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.meal.ui.IngredientManagementSection(
                        ingredients = ingredients,
                        recipeIngredients = recipes,
                        bazarCategories = bazarCategories,
                        bazarItems = bazarItems,
                        onAddIngredient = { name, cat, unit ->
                            addedTriple = Triple(name, cat, unit)
                        },
                        onUpdateIngredient = {},
                        onDeleteIngredient = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Only items present in Bazar categories are shown
        composeRule.onNodeWithTag("master_ingredient_card_${ruiIng.id}").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("master_ingredient_card_${nonBazarEggplant.id}").assertDoesNotExist()

        // Open Add Master Ingredient sheet and verify strict dropdown (no free text input)
        composeRule.onNodeWithTag("add_master_ingredient_btn").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("master_ing_category_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("master_ing_name_dropdown").assertIsDisplayed()
        composeRule.onNodeWithTag("master_ing_name_input").assertDoesNotExist()
        // আলু in শাকসবজি is already added, so dropdown shows all-added notice
        composeRule.onNodeWithText("সব বাজার আইটেম ইতোমধ্যে যুক্ত আছে").assertIsDisplayed()

        // Switch category to মাছ and verify already-added রুই মাছ is excluded, leaving only টাকি
        composeRule.onAllNodes(hasText("শাকসবজি") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()
        composeRule.onAllNodes(hasText("মাছ") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()

        // Open name dropdown and verify রুই মাছ is not an option
        composeRule.onAllNodes(hasText("টাকি") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()
        assertEquals(0, composeRule.onAllNodes(hasText("রুই মাছ") and hasClickAction()).fetchSemanticsNodes().size)
        composeRule.onAllNodes(hasText("টাকি") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("sheet_save_btn").performClick()

        assertEquals(Triple("টাকি", "মাছ", "কেজি"), addedTriple)
    }

    @Test
    fun `migration 4 to 5 adds source column defaulting to AI on existing meal plans`() {
        val dbName = "migration45_test_${System.currentTimeMillis()}.db"
        val factory = FrameworkSQLiteOpenHelperFactory()
        val callback = object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(sqDb: SupportSQLiteDatabase) {
                sqDb.execSQL("CREATE TABLE IF NOT EXISTS `meal_plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `month` INTEGER NOT NULL, `year` INTEGER NOT NULL, `status` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL)")
                sqDb.execSQL("INSERT INTO `meal_plans` VALUES(1, 12, 2026, 'SAVED', 1000, 1000)")
            }
            override fun onUpgrade(sqDb: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val helper = factory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        val v4Db = helper.writableDatabase
        AppDatabase.MIGRATION_4_5.migrate(v4Db)

        val cursor = v4Db.query("SELECT month, year, source FROM meal_plans WHERE id = 1")
        assertTrue(cursor.moveToFirst())
        assertEquals(12, cursor.getInt(0))
        assertEquals(2026, cursor.getInt(1))
        assertEquals(com.example.meal.data.model.MealPlanSource.AI, cursor.getString(2))
        cursor.close()
        v4Db.close()
        context.deleteDatabase(dbName)
    }

    @Test
    fun `MealListScreen shows accept beside regenerate for AI plan, hides regenerate for offline plan, and removes month chip strip`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val categories = db.foodDao().getAllCategoriesSync()
        val brokenDay = com.example.meal.data.model.MealPlanDayEntity(
            id = 21L,
            mealPlanId = 5L,
            date = "2026-12-13",
            dayName = "রবিবার",
            weekNumber = 2,
            breakfastBaseItem = "",
            breakfastItemIdsJson = "[${foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id}]",
            breakfastLocked = false,
            lunchBaseItem = "",
            lunchVegetableIdsJson = "[${foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id}]",
            lunchCurryIdsJson = "[${foods.first { it.foodType == FoodType.FISH }.id}]",
            lunchBhortaIdsJson = "[]",
            lunchDalIncluded = false,
            lunchSaladIdsJson = "[]",
            lunchExtraIdsJson = "[]",
            lunchLocked = false,
            dinnerBaseItem = "",
            dinnerItemIdsJson = "[]",
            dinnerLocked = false,
            mealType = "normal",
            validationStatus = com.example.meal.data.model.DayValidationStatus.INVALID,
            validationErrorsJson = "[\"আগের দিনের খাবার পুনরাবৃত্তি হয়েছে\"]"
        )
        val extraSavedPlan = com.example.meal.data.model.MealPlanEntity(
            id = 6L,
            month = 11,
            year = 2026,
            source = com.example.meal.data.model.MealPlanSource.AI
        )
        val aiPlan = com.example.meal.data.model.MealPlanEntity(
            id = 5L,
            month = 12,
            year = 2026,
            source = com.example.meal.data.model.MealPlanSource.AI
        )
        val offlinePlan = aiPlan.copy(source = com.example.meal.data.model.MealPlanSource.OFFLINE)

        val planSourceState = androidx.compose.runtime.mutableStateOf(aiPlan)
        var acceptedDay: com.example.meal.data.model.MealPlanDayEntity? = null

        composeRule.setContent {
            MyApplicationTheme {
                MealListScreen(
                    activeTab = MealListTab.SAVED_MONTHLY,
                    onSelectTab = {},
                    selectedMonth = 12,
                    selectedYear = 2026,
                    allSavedPlans = listOf(extraSavedPlan, planSourceState.value),
                    currentPlan = planSourceState.value,
                    planDays = listOf(brokenDay),
                    categories = categories,
                    foods = foods,
                    aiConfig = null,
                    generationState = MealGenerationUiState(),
                    offlineSettings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                    offlineState = OfflinePlannerUiState(),
                    onSelectMonthYear = { _, _ -> },
                    onRegenerateWeek = {},
                    onUpdateDayManual = {},
                    onDeletePlan = {},
                    onRegenerateSavedDay = {},
                    onAcceptSavedDay = { acceptedDay = it },
                    onClearMessages = {},
                    onOpenGroceryForWeek = {},
                    onRevalidateOfflinePlan = {},
                    onResetOfflinePlan = {},
                    onSelectOfflineWeek = {},
                    onSaveOfflinePlanToMonthlyDb = {},
                    onOpenPlanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        // 1. Redundant saved-month chip strip is removed (November 2026 chip must not exist)
        composeRule.onNodeWithText("নভেম্বর ২০২৬").assertDoesNotExist()

        // 2. AI plan shows both individual regenerate and accept icon on broken day, plus week regenerate button
        composeRule.onNodeWithTag("regenerate_week_btn").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_saved_day_btn_2026-12-13").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("accept_saved_day_btn_2026-12-13").performScrollTo().assertIsDisplayed().performClick()
        assertEquals("2026-12-13", acceptedDay?.date)

        // 3. Switching to Offline-generated plan hides regenerate icons while keeping accept icon
        composeRule.runOnUiThread { planSourceState.value = offlinePlan }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("regenerate_week_btn").assertDoesNotExist()
        composeRule.onNodeWithTag("regenerate_saved_day_btn_2026-12-13").assertDoesNotExist()
        composeRule.onNodeWithTag("accept_saved_day_btn_2026-12-13").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `MealDayCard accepted day keeps Accept interactive and toggles error box via exclamation icon`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val categories = db.foodDao().getAllCategoriesSync()
        val foods = db.foodDao().getAllFoodItemsSync()
        val acceptedDayState = androidx.compose.runtime.mutableStateOf(
            com.example.meal.data.model.MealPlanDayEntity(
                id = 20L,
                mealPlanId = 5L,
                date = "2026-12-14",
                dayName = "সোমবার",
                weekNumber = 2,
                breakfastBaseItem = "",
                breakfastItemIdsJson = "[${foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id}]",
                breakfastLocked = false,
                lunchBaseItem = "",
                lunchVegetableIdsJson = "[${foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id}]",
                lunchCurryIdsJson = "[${foods.first { it.foodType == FoodType.FISH }.id}]",
                lunchBhortaIdsJson = "[]",
                lunchDalIncluded = false,
                lunchSaladIdsJson = "[]",
                lunchExtraIdsJson = "[]",
                lunchLocked = false,
                dinnerBaseItem = "",
                dinnerItemIdsJson = "[]",
                dinnerLocked = false,
                mealType = "normal",
                validationStatus = com.example.meal.data.model.DayValidationStatus.ACCEPTED,
                validationErrorsJson = "[\"আগের দিনের খাবার পুনরাবৃত্তি হয়েছে\"]"
            )
        )
        val plan = com.example.meal.data.model.MealPlanEntity(
            id = 5L,
            month = 12,
            year = 2026,
            source = com.example.meal.data.model.MealPlanSource.AI
        )

        composeRule.setContent {
            MyApplicationTheme {
                MealListScreen(
                    activeTab = MealListTab.SAVED_MONTHLY,
                    onSelectTab = {},
                    selectedMonth = 12,
                    selectedYear = 2026,
                    allSavedPlans = listOf(plan),
                    currentPlan = plan,
                    planDays = listOf(acceptedDayState.value),
                    categories = categories,
                    foods = foods,
                    aiConfig = null,
                    generationState = MealGenerationUiState(),
                    offlineSettings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                    offlineState = OfflinePlannerUiState(),
                    onSelectMonthYear = { _, _ -> },
                    onRegenerateWeek = {},
                    onUpdateDayManual = {},
                    onDeletePlan = {},
                    onRegenerateSavedDay = {},
                    onAcceptSavedDay = { d ->
                        val nextStatus = if (d.validationStatus == com.example.meal.data.model.DayValidationStatus.ACCEPTED) {
                            com.example.meal.data.model.DayValidationStatus.INVALID
                        } else {
                            com.example.meal.data.model.DayValidationStatus.ACCEPTED
                        }
                        acceptedDayState.value = d.copy(validationStatus = nextStatus)
                    },
                    onClearMessages = {},
                    onOpenGroceryForWeek = {},
                    onRevalidateOfflinePlan = {},
                    onResetOfflinePlan = {},
                    onSelectOfflineWeek = {},
                    onSaveOfflinePlanToMonthlyDb = {},
                    onOpenPlanner = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Accepted state hides error box initially and shows red exclamation toggle beside গৃহীত
        composeRule.onNodeWithTag("toggle_error_saved_day_btn_2026-12-14").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("গৃহীত").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_day_error_box_2026-12-14").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_error_saved_day_btn_2026-12-14").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("saved_day_error_box_2026-12-14").performScrollTo().assertIsDisplayed()

        // Clicking exclamation icon again hides error box
        composeRule.onNodeWithTag("toggle_error_saved_day_btn_2026-12-14").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("saved_day_error_box_2026-12-14").assertDoesNotExist()

        // Accept icon remains interactive to unaccept and revert to ত্রুটি
        composeRule.onNodeWithTag("accept_saved_day_btn_2026-12-14").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ত্রুটি").assertIsDisplayed()
        composeRule.onNodeWithTag("saved_day_error_box_2026-12-14").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `ParsedDayPreviewCard shows accept icon beside regenerate and keeps accept interactive with error toggle`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val foodMap = foods.associateBy { it.id }
        val sampleDay = ParsedDayPlan(
            date = "2026-12-05",
            dayName = "Saturday",
            weekNumber = 1,
            mealType = "normal",
            breakfastBaseItem = "",
            breakfastItemIds = listOf(foods.first { it.foodType == FoodType.BREAKFAST_SHORT }.id),
            lunchBaseItem = "",
            lunchVegetableIds = listOf(foods.first { it.foodType == FoodType.VEGETABLE_FRY }.id),
            lunchCurryIds = listOf(foods.first { it.containsFish }.id),
            lunchBhortaIds = emptyList(),
            lunchDalIncluded = true,
            lunchSaladIds = emptyList(),
            lunchExtraIds = emptyList(),
            dinnerBaseItem = "",
            dinnerItemIds = emptyList()
        )
        val accepted = androidx.compose.runtime.mutableStateOf(false)
        composeRule.setContent {
            MyApplicationTheme {
                ParsedDayPreviewCard(
                    day = sampleDay,
                    dayErrors = listOf("নিয়ম ভঙ্গ ত্রুটি"),
                    foodMap = foodMap,
                    isAccepted = accepted.value,
                    onRegenerateDay = {},
                    onAcceptDay = { accepted.value = !accepted.value }
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("regenerate_day_btn_2026-12-05").assertIsDisplayed()
        composeRule.onNodeWithTag("day_error_box_2026-12-05").assertIsDisplayed()
        composeRule.onNodeWithTag("accept_day_btn_2026-12-05").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertTrue(accepted.value)
        composeRule.onNodeWithText("গৃহীত").assertIsDisplayed()
        composeRule.onNodeWithTag("regenerate_day_btn_2026-12-05").assertDoesNotExist()

        // Accepted card hides error box initially and shows red exclamation toggle beside গৃহীত
        composeRule.onNodeWithTag("day_error_box_2026-12-05").assertDoesNotExist()
        composeRule.onNodeWithTag("toggle_error_day_btn_2026-12-05").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_error_box_2026-12-05").assertIsDisplayed()

        // Clicking exclamation icon again hides error box
        composeRule.onNodeWithTag("toggle_error_day_btn_2026-12-05").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("day_error_box_2026-12-05").assertDoesNotExist()

        // Accept button remains interactive to unaccept and restore নিয়ম ভঙ্গ + error box
        composeRule.onNodeWithTag("accept_day_btn_2026-12-05").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals(false, accepted.value)
        composeRule.onNodeWithText("নিয়ম ভঙ্গ").assertIsDisplayed()
        composeRule.onNodeWithTag("day_error_box_2026-12-05").assertIsDisplayed()
    }

    @Test
    fun `acceptSavedDay toggles ACCEPTED status, preserves errors, and survives unrelated day lock toggles`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val repo = MealRepository(db, cryptoHelper)
        val offlineFoods = OfflineMealPlannerTest.seedAll85OfflineFoods()
        val success = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(1)).generateForDates(
            dates = MealCalendarHelper.allDatesInMonth(2, 2025),
            allFoods = offlineFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        ) as com.example.meal.domain.offline.OfflineGenerationOutcome.Success

        repo.saveOfflinePlanToMonth(success.plan)
        val plan = db.mealPlanDao().getMealPlanForMonthSync(2, 2025)!!
        assertEquals(com.example.meal.data.model.MealPlanSource.OFFLINE, plan.source)

        val days = db.mealPlanDao().getDaysForPlanSync(plan.id)
        val day1Dal = days[0].copy(lunchDalIncluded = true)
        val day2Broken = days[1].copy(
            lunchDalIncluded = true,
            validationStatus = com.example.meal.data.model.DayValidationStatus.INVALID,
            validationErrorsJson = "[\"পরপর দুই দিন ডাল\"]"
        )
        db.mealPlanDao().updateDay(day1Dal)
        db.mealPlanDao().updateDay(day2Broken)

        // Accepting broken day2 marks it ACCEPTED while preserving its error text
        val nowAccepted = repo.acceptSavedDay(day2Broken)
        assertTrue(nowAccepted)
        val acceptedEntity = db.mealPlanDao().getDaysForPlanSync(plan.id).first { it.date == day2Broken.date }
        assertEquals(com.example.meal.data.model.DayValidationStatus.ACCEPTED, acceptedEntity.validationStatus)
        assertTrue(acceptedEntity.validationErrorsJson.contains("ডাল"))

        // Toggling lock on another day (day1Dal) preserves accepted status on day2Broken (which still has errors)
        repo.updateDayAndRevalidate(day1Dal.copy(breakfastLocked = true))
        val stillAccepted = db.mealPlanDao().getDaysForPlanSync(plan.id).first { it.date == day2Broken.date }
        assertEquals(com.example.meal.data.model.DayValidationStatus.ACCEPTED, stillAccepted.validationStatus)

        // Calling acceptSavedDay again on ACCEPTED day reverts it back to INVALID with restored errors
        val nowAcceptedAfterToggle = repo.acceptSavedDay(stillAccepted)
        assertEquals(false, nowAcceptedAfterToggle)
        val revertedEntity = db.mealPlanDao().getDaysForPlanSync(plan.id).first { it.date == day2Broken.date }
        assertEquals(com.example.meal.data.model.DayValidationStatus.INVALID, revertedEntity.validationStatus)
        assertTrue(revertedEntity.validationErrorsJson.isNotBlank() && revertedEntity.validationErrorsJson != "[]")
    }

    @Test
    fun `OfflineMealListContent auto-hides notifications after 3 seconds and shows saved button status`() = runTest {
        val offlineFoods = OfflineMealPlannerTest.seedAll85OfflineFoods()
        val success = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(1)).generateForDates(
            dates = MealCalendarHelper.allDatesInMonth(12, 2026),
            allFoods = offlineFoods,
            dalMin = 2,
            saladProb = 0.4,
            maxAttempts = 500
        ) as com.example.meal.domain.offline.OfflineGenerationOutcome.Success

        val savedFlag = androidx.compose.runtime.mutableStateOf(false)
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            MyApplicationTheme {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    com.example.meal.ui.OfflineMealListContent(
                        selectedFoodCount = 85,
                        settings = com.example.data.preferences.OfflineGeneratorSettings(monthKey = "2026-12"),
                        state = OfflinePlannerUiState(
                            plan = success.plan,
                            report = success.report,
                            statusMessage = "তৈরি করা বাতিল করা হয়েছে।",
                            savedMessage = "31 দিনের অফলাইন প্ল্যান মাসের প্ল্যানে সংরক্ষিত হয়েছে।",
                            isSavedToMonthlyPlan = savedFlag.value,
                            selectedWeekIndex = 1
                        ),
                        onRevalidate = {},
                        onReset = {},
                        onSelectWeekIndex = {},
                        onSaveToMonthlyPlan = { savedFlag.value = true }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("offline_status_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_saved_banner").assertIsDisplayed()
        composeRule.onNodeWithText("মাসের প্ল্যানে সেভ করুন (ফর্দের জন্য)").assertIsDisplayed()

        // Clicking save changes button to saved status
        composeRule.onNodeWithTag("offline_save_to_month_btn").performClick()
        composeRule.mainClock.advanceTimeBy(100)
        assertTrue(savedFlag.value)
        composeRule.onNodeWithText("মাসের প্ল্যানে সেভ করা হয়েছে ✓").assertIsDisplayed()

        // After 3+ seconds, both notification banners hide automatically
        composeRule.mainClock.advanceTimeBy(3_500)
        composeRule.onNodeWithTag("offline_status_banner").assertDoesNotExist()
        composeRule.onNodeWithTag("offline_saved_banner").assertDoesNotExist()
    }

    @Test
    fun `OfflineMealPlanSection weekly plan type shows month switcher and 7-day week dropdown`() = runTest {
        val settingsState = mutableStateOf(
            com.example.data.preferences.OfflineGeneratorSettings(
                planType = com.example.meal.domain.offline.OfflinePlanType.WEEK.name,
                monthKey = "2026-12",
                weekStartDate = "2026-12-01"
            )
        )

        composeRule.setContent {
            MyApplicationTheme {
                com.example.meal.ui.OfflineMealPlanSection(
                    selectedFoodCount = 50,
                    settings = settingsState.value,
                    state = com.example.meal.ui.OfflinePlannerUiState(),
                    onUpdateSettings = { settingsState.value = it },
                    onGenerate = {},
                    onCancelGeneration = {},
                    onRevalidate = {},
                    onReset = {},
                    onSelectWeekIndex = {},
                    onSaveToMonthlyPlan = {}
                )
            }
        }

        // Verify weekly chip is selected
        composeRule.onNodeWithTag("offline_plan_type_week").assertIsDisplayed()

        // Month switcher is displayed
        composeRule.onNodeWithText("ডিসেম্বর ২০২৬").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_week_prev_month_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("offline_week_next_month_btn").assertIsDisplayed()

        // Dropdown is displayed with Week 1 selected
        composeRule.onNodeWithTag("offline_week_dropdown").assertIsDisplayed()
        composeRule.onNodeWithText("১ম সপ্তাহ (১-৭ তারিখ)").assertIsDisplayed()

        // Manual text field from previous implementation is no longer displayed
        composeRule.onNodeWithText("সপ্তাহের শুরুর তারিখ (YYYY-MM-DD)").assertDoesNotExist()

        // Click dropdown to expand and select Week 2 (৮-১৪ তারিখ)
        composeRule.onAllNodes(hasText("১ম সপ্তাহ (১-৭ তারিখ)") and hasClickAction())[0].performClick()
        composeRule.waitForIdle()

        composeRule.onAllNodes(hasText("২য় সপ্তাহ (৮-১৪ তারিখ)") and hasClickAction()).onLast().performClick()
        composeRule.waitForIdle()

        // Verify updated settings weekStartDate
        assertEquals("2026-12-08", settingsState.value.weekStartDate)
    }

    @Test
    fun `GroceryListScreen missing dishes section is collapsed by default and toggles expand collapse`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foods = db.foodDao().getAllFoodItemsSync()
        val missingDish = foods.first()
        val plan = com.example.meal.data.model.MealPlanEntity(
            id = 11L,
            month = 12,
            year = 2026
        )

        composeRule.setContent {
            MyApplicationTheme {
                com.example.meal.ui.GroceryListScreen(
                    selectedMonth = 12,
                    selectedYear = 2026,
                    currentPlan = plan,
                    groceryUiState = com.example.meal.ui.GroceryUiState(
                        missingDishes = listOf(
                            com.example.meal.domain.MissingIngredientDish(
                                foodItem = missingDish,
                                occurrences = 2
                            )
                        )
                    ),
                    groceryItems = emptyList(),
                    recipeIngredients = emptyList(),
                    onSelectWeek = {},
                    onChangeServings = {},
                    onRefreshList = {},
                    onTogglePurchased = {},
                    onUpdateQty = { _, _ -> },
                    onAddCustomItem = { _, _, _, _ -> },
                    onDeleteItem = {},
                    onResetPurchased = {},
                    onPrepareBazarTransfer = {},
                    onConfirmBazarTransfer = {},
                    onDismissBazarTransfer = {},
                    onAddIngredientToFood = { _, _, _, _, _ -> },
                    onUpdateFoodIngredient = { _, _, _, _, _ -> },
                    onDeleteFoodIngredient = {},
                    onNavigateToMealPlan = {}
                )
            }
        }
        composeRule.waitForIdle()

        // Header visible, list content collapsed by default
        composeRule.onNodeWithTag("missing_dishes_toggle_row").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("উপকরণ ম্যাপ করা দরকার (১টি খাবার)").assertIsDisplayed()
        composeRule.onNodeWithTag("missing_dishes_list_content").assertDoesNotExist()

        // Clicking header expands list content
        composeRule.onNodeWithTag("missing_dishes_toggle_row").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("missing_dishes_list_content").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("উপকরণ যোগ").assertIsDisplayed()

        // Clicking header again collapses list content
        composeRule.onNodeWithTag("missing_dishes_toggle_row").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("missing_dishes_list_content").assertDoesNotExist()
    }

    @Test
    fun `BazarRepository separates egg and vegetable categories and excludes bhaji dish items from shakshobji`() = runTest {
        val bazarRepo = com.example.data.repository.BazarRepository(db)
        bazarRepo.ensureMonthExists("2026-12")

        val categories = db.categoryDao().getCategoriesSync()
        val eggCat = categories.find { it.name == "ডিম" }
        val vegCat = categories.find { it.name == "শাকসবজি" }
        val legacyEggVeg = categories.find { it.name == "ডিম ও সবজি" }

        assertNotNull(eggCat)
        assertEquals("🥚", eggCat?.emoji)
        assertEquals(6, eggCat?.sortOrder)

        assertNotNull(vegCat)
        assertEquals("🥬", vegCat?.emoji)
        assertEquals(7, vegCat?.sortOrder)

        assertTrue(legacyEggVeg == null)

        val items = db.itemDao().getItemsForMonthSync("2026-12")
        // No generic 'কাঁচা সবজি'
        assertTrue(items.none { it.name == "কাঁচা সবজি" })

        // 'ডিম' is under egg category
        val eggItems = items.filter { it.categoryId == eggCat!!.id }
        assertTrue(eggItems.any { it.name == "ডিম" })

        // Raw vegetables are under 'শাকসবজি'
        val vegItems = items.filter { it.categoryId == vegCat!!.id }
        val vegNames = vegItems.map { it.name }.toSet()

        assertTrue("আলু" in vegNames)
        assertTrue("পটল" in vegNames)
        assertTrue("মিষ্টি কুমড়া" in vegNames)
        assertTrue("লাউ" in vegNames)
        assertTrue("ফুলকপি" in vegNames)
        assertTrue("বেগুন" in vegNames)
        assertTrue("টমেটো" in vegNames)
        assertTrue("কাঁচা পেঁপে" in vegNames)
        assertTrue("ভেন্ডি" in vegNames)
        assertTrue("শিম" in vegNames)
        assertTrue("বরবটি" in vegNames)

        // Cooked bhaji dish items must NOT be in 'শাকসবজি'
        assertFalse("পটল ভাজি" in vegNames)
        assertFalse("মিষ্টি কুমড়া ভাজি" in vegNames)
        assertFalse("আলু ভাজি" in vegNames)
        assertFalse("চামড়া ভাজি" in vegNames)
        assertFalse("কচুর পাতা ঘণ্ট" in vegNames)
    }

    @Test
    fun `BazarRepository seamlessly upgrades existing month with legacy ডিম ও সবজি, removes কাঁচা সবজি and bhaji items`() = runTest {
        // Manually create legacy state with "ডিম ও সবজি"
        val legacyCatId = db.categoryDao().insertCategory(
            CategoryEntity(name = "ডিম ও সবজি", emoji = "🥚", sortOrder = 6)
        )
        db.monthDao().insertMonth(com.example.data.model.MonthEntity(key = "2026-12", budget = 20000.0))
        db.itemDao().insertItems(
            listOf(
                ItemEntity(monthKey = "2026-12", categoryId = legacyCatId, name = "ডিম", buyQty = 3.0, buyUnit = "খাচি", rate = 366.67, refQty = 3.0, refUnit = "খাচি", estimated = 1100.0, actualPrice = null, done = false, disabled = false, sortOrder = 1),
                ItemEntity(monthKey = "2026-12", categoryId = legacyCatId, name = "কাঁচা সবজি", buyQty = 1.0, buyUnit = "সরাসরি টাকা", rate = 1500.0, refQty = 1.0, refUnit = "সরাসরি টাকা", estimated = 1500.0, actualPrice = null, done = false, disabled = false, sortOrder = 2),
                ItemEntity(monthKey = "2026-12", categoryId = legacyCatId, name = "আলু", buyQty = 5.0, buyUnit = "কেজি", rate = 30.0, refQty = 1.0, refUnit = "কেজি", estimated = 150.0, actualPrice = null, done = false, disabled = false, sortOrder = 3),
                ItemEntity(monthKey = "2026-12", categoryId = legacyCatId, name = "পটল ভাজি", buyQty = 1.0, buyUnit = "কেজি", rate = 60.0, refQty = 1.0, refUnit = "কেজি", estimated = 60.0, actualPrice = null, done = false, disabled = false, sortOrder = 4)
            )
        )

        val bazarRepo = com.example.data.repository.BazarRepository(db)
        bazarRepo.ensureMonthExists("2026-12")

        val categories = db.categoryDao().getCategoriesSync()
        val eggCat = categories.find { it.name == "ডিম" }
        val vegCat = categories.find { it.name == "শাকসবজি" }
        assertNotNull(eggCat)
        assertNotNull(vegCat)
        assertTrue(categories.none { it.name == "ডিম ও সবজি" })

        val items = db.itemDao().getItemsForMonthSync("2026-12")
        assertTrue(items.none { it.name == "কাঁচা সবজি" })
        assertTrue(items.none { it.name == "পটল ভাজি" })

        val potato = items.first { it.name == "আলু" }
        assertEquals(vegCat!!.id, potato.categoryId)

        val egg = items.first { it.name == "ডিম" }
        assertEquals(eggCat!!.id, egg.categoryId)

        // Raw vegetables exist in 'শাকসবজি'
        assertTrue(items.any { it.name == "পটল" && it.categoryId == vegCat.id })
    }

    @Test
    fun `BazarRepository seeds all meat and fish items from meal list including duck and missing fishes`() = runTest {
        val bazarRepo = com.example.data.repository.BazarRepository(db)
        bazarRepo.ensureMonthExists("2026-12")

        val categories = db.categoryDao().getCategoriesSync()
        val meatCat = categories.first { it.name == "মাংস" }
        val fishCat = categories.first { it.name == "মাছ" }

        val items = db.itemDao().getItemsForMonthSync("2026-12")
        val meatNames = items.filter { it.categoryId == meatCat.id }.map { it.name }.toSet()
        val fishNames = items.filter { it.categoryId == fishCat.id }.map { it.name }.toSet()

        // All 9 meat items from meal list are present
        assertTrue("হাঁস" in meatNames)
        assertTrue("গরুর মাংস" in meatNames)
        assertTrue("গরুর কলিজা" in meatNames)
        assertTrue("গরুর ফেফসা" in meatNames)
        assertTrue("গরুর মগজ" in meatNames)
        assertTrue("খাসির পা" in meatNames)
        assertTrue("ভুঁড়ি" in meatNames)
        assertTrue("ব্রয়লার মুরগি" in meatNames)
        assertTrue("সোনালী মুরগি" in meatNames)

        // All 12 fish items from meal list are present
        assertTrue("তেলাপিয়া" in fishNames)
        assertTrue("পাবদা" in fishNames)
        assertTrue("পুটি" in fishNames)
        assertTrue("বেলে" in fishNames)
        assertTrue("টাকি" in fishNames)
        assertTrue("চিংড়ি" in fishNames)
        assertTrue("বাটা" in fishNames)
        assertTrue("টেংরা" in fishNames)
        assertTrue("পাকাল" in fishNames)
        assertTrue("জিয়েল" in fishNames)
        assertTrue("ইলিশ" in fishNames)
        assertTrue(fishNames.any { "রুই" in it })
    }

    @Test
    fun `BazarRepository upgrades existing month to add missing duck and missing fishes from meal list`() = runTest {
        val meatCatId = db.categoryDao().insertCategory(CategoryEntity(name = "মাংস", emoji = "🥩", sortOrder = 5))
        val fishCatId = db.categoryDao().insertCategory(CategoryEntity(name = "মাছ", emoji = "🐟", sortOrder = 4))
        db.monthDao().insertMonth(com.example.data.model.MonthEntity(key = "2026-12", budget = 20000.0))

        // Existing items with legacy names and missing duck and tilapia/pabda/puti/bele
        db.itemDao().insertItems(
            listOf(
                ItemEntity(monthKey = "2026-12", categoryId = meatCatId, name = "গরু", buyQty = 1.5, buyUnit = "কেজি", rate = 800.0, refQty = 1.5, refUnit = "কেজি", estimated = 1200.0, actualPrice = null, done = false, disabled = false, sortOrder = 1),
                ItemEntity(monthKey = "2026-12", categoryId = fishCatId, name = "রুই মাছ", buyQty = 4.0, buyUnit = "পিস", rate = 300.0, refQty = 4.0, refUnit = "পিস", estimated = 1200.0, actualPrice = null, done = false, disabled = false, sortOrder = 2)
            )
        )

        val bazarRepo = com.example.data.repository.BazarRepository(db)
        bazarRepo.ensureMonthExists("2026-12")

        val items = db.itemDao().getItemsForMonthSync("2026-12")
        val meatNames = items.filter { it.categoryId == meatCatId }.map { it.name }.toSet()
        val fishNames = items.filter { it.categoryId == fishCatId }.map { it.name }.toSet()

        // "গরু" was renamed to "গরুর মাংস"
        assertTrue("গরুর মাংস" in meatNames)
        // Missing "হাঁস" was inserted
        assertTrue("হাঁস" in meatNames)

        // Missing fish items were inserted
        assertTrue("তেলাপিয়া" in fishNames)
        assertTrue("পাবদা" in fishNames)
        assertTrue("পুটি" in fishNames)
        assertTrue("বেলে" in fishNames)
    }

    @Test
    fun `MealDatabaseSeeder upgrades ingredients categorized as ডিম ও সবজি to ডিম and শাকসবজি`() = runTest {
        // Manually insert legacy ingredients
        db.foodDao().insertIngredient(
            com.example.meal.data.model.IngredientEntity(name = "ডিম", category = "ডিম ও সবজি", defaultUnit = "পিস")
        )
        db.foodDao().insertIngredient(
            com.example.meal.data.model.IngredientEntity(name = "আলু", category = "ডিম ও সবজি", defaultUnit = "গ্রাম")
        )
        db.foodDao().insertIngredient(
            com.example.meal.data.model.IngredientEntity(name = "বেগুন", category = "ডিম ও সবজি", defaultUnit = "গ্রাম")
        )

        MealDatabaseSeeder.ensureSeeded(db)

        val ingredients = db.foodDao().getAllIngredientsSync()
        val egg = ingredients.first { it.name == "ডিম" }
        val potato = ingredients.first { it.name == "আলু" }
        val eggplant = ingredients.first { it.name == "বেগুন" }

        assertEquals("ডিম", egg.category)
        assertEquals("শাকসবজি", potato.category)
        assertEquals("শাকসবজি", eggplant.category)
    }

    @Test
    fun `BazarRepository splits combined spice item দারচিনি, এলাচ, তেজপাতা into three separate items for existing month`() = runTest {
        val spiceCatId = db.categoryDao().insertCategory(CategoryEntity(name = "মসলা", emoji = "🌶️", sortOrder = 1))
        db.monthDao().insertMonth(com.example.data.model.MonthEntity(key = "2026-12", budget = 20000.0))
        db.itemDao().insertItems(
            listOf(
                ItemEntity(monthKey = "2026-12", categoryId = spiceCatId, name = "জিরা", buyQty = 0.5, buyUnit = "কেজি", rate = 380.0, refQty = 0.5, refUnit = "কেজি", estimated = 190.0, actualPrice = null, done = false, disabled = false, sortOrder = 4),
                ItemEntity(monthKey = "2026-12", categoryId = spiceCatId, name = "দারচিনি, এলাচ, তেজপাতা", buyQty = 1.0, buyUnit = "সরাসরি টাকা", rate = 150.0, refQty = 1.0, refUnit = "সরাসরি টাকা", estimated = 150.0, actualPrice = null, done = false, disabled = false, sortOrder = 5),
                ItemEntity(monthKey = "2026-12", categoryId = spiceCatId, name = "শুকনা মরিচ", buyQty = 1.0, buyUnit = "সরাসরি টাকা", rate = 40.0, refQty = 1.0, refUnit = "সরাসরি টাকা", estimated = 40.0, actualPrice = null, done = false, disabled = false, sortOrder = 6)
            )
        )

        val bazarRepo = com.example.data.repository.BazarRepository(db)
        bazarRepo.ensureMonthExists("2026-12")

        val spiceItems = db.itemDao().getItemsForMonthSync("2026-12")
            .filter { it.categoryId == spiceCatId }
            .sortedBy { it.sortOrder }

        assertTrue(spiceItems.none { it.name.contains(",") })

        val daruchini = spiceItems.find { it.name == "দারচিনি" }
        val elach = spiceItems.find { it.name == "এলাচ" }
        val tezpata = spiceItems.find { it.name == "তেজপাতা" }

        assertNotNull(daruchini)
        assertNotNull(elach)
        assertNotNull(tezpata)

        assertEquals(30.0, daruchini!!.estimated, 0.001)
        assertEquals("সরাসরি টাকা", daruchini.buyUnit)
        assertEquals(100.0, elach!!.estimated, 0.001)
        assertEquals("সরাসরি টাকা", elach.buyUnit)
        assertEquals(30.0, tezpata!!.estimated, 0.001)
        assertEquals("সরাসরি টাকা", tezpata.buyUnit)

        // Verify order preserved between জিরা and শুকনা মরিচ
        assertEquals(listOf("জিরা", "দারচিনি", "এলাচ", "তেজপাতা", "শুকনা মরিচ"), spiceItems.map { it.name })
    }

    @Test
    fun `all 85 seeded food items have default recipes and 31-day plans fit within monthly Bazar budgets`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val categories = db.foodDao().getAllCategoriesSync()
        val categoriesById = categories.associateBy { it.id }
        val foods = db.foodDao().getAllFoodItemsSync()
        val recipeIngredients = db.foodDao().getAllRecipeIngredientsSync()
        val recipesByFood = recipeIngredients.groupBy { it.foodItemId }

        assertEquals(85, foods.size)
        val missingFoods = foods.filter { recipesByFood[it.id].isNullOrEmpty() }
        assertTrue(
            "All 85 seeded foods should have default recipes, missing: ${missingFoods.map { "${it.itemCode}:${it.name}" }}",
            missingFoods.isEmpty()
        )

        val offlineFoods = foods.map {
            com.example.meal.domain.offline.OfflineFoodItem(
                id = it.id,
                itemCode = it.itemCode,
                name = it.name,
                group = when (categoriesById[it.categoryId]?.categoryType) {
                    com.example.meal.data.model.CategoryType.BREAKFAST_NORMAL -> com.example.meal.domain.offline.OfflineFoodGroup.BREAKFAST
                    com.example.meal.data.model.CategoryType.LUNCH_SHORT -> com.example.meal.domain.offline.OfflineFoodGroup.BHORTA
                    com.example.meal.data.model.CategoryType.LUNCH_VEGETABLE -> com.example.meal.domain.offline.OfflineFoodGroup.FRY
                    com.example.meal.data.model.CategoryType.LUNCH_CURRY -> com.example.meal.domain.offline.OfflineFoodGroup.CURRY
                    com.example.meal.data.model.CategoryType.LUNCH_MEAT -> com.example.meal.domain.offline.OfflineFoodGroup.MEAT
                    com.example.meal.data.model.CategoryType.LUNCH_EGG -> com.example.meal.domain.offline.OfflineFoodGroup.EGG
                    com.example.meal.data.model.CategoryType.LUNCH_FISH -> com.example.meal.domain.offline.OfflineFoodGroup.FISH
                    com.example.meal.data.model.CategoryType.LUNCH_EXTRA -> com.example.meal.domain.offline.OfflineFoodGroup.SALAD
                    else -> com.example.meal.domain.offline.OfflineFoodGroup.DAL
                },
                type = when {
                    it.isBhorta -> com.example.meal.domain.offline.OfflineFoodRuleType.BHORTA
                    it.isDal -> com.example.meal.domain.offline.OfflineFoodRuleType.DAL
                    it.containsMeat -> com.example.meal.domain.offline.OfflineFoodRuleType.MEAT
                    it.containsFish -> com.example.meal.domain.offline.OfflineFoodRuleType.FISH
                    it.containsEgg -> com.example.meal.domain.offline.OfflineFoodRuleType.EGG
                    else -> com.example.meal.domain.offline.OfflineFoodRuleType.VEG
                },
                selected = true,
                isSkinFry = it.isSkinFry
            )
        }

        fun toBaseGrams(line: com.example.meal.domain.AggregatedGroceryLine?): Double {
            if (line == null) return 0.0
            return when (line.unit) {
                "কেজি", "লিটার" -> line.quantity * 1000.0
                else -> line.quantity
            }
        }

        for (seed in 1..20) {
            val outcome = com.example.meal.domain.offline.OfflineMealGenerator(kotlin.random.Random(seed)).generate(
                allFoods = offlineFoods,
                settings = com.example.meal.domain.offline.OfflineMealPlanSettings(
                    planType = com.example.meal.domain.offline.OfflinePlanType.MONTH,
                    monthKey = "2026-12",
                    weekStartDate = "2026-12-01",
                    customStartDate = "2026-12-01",
                    customDays = 31,
                    dalMin = 2,
                    saladProb = 0.4,
                    maxAttempts = 500
                )
            )
            assertTrue("Seed $seed failed", outcome is com.example.meal.domain.offline.OfflineGenerationOutcome.Success)
            val days = (outcome as com.example.meal.domain.offline.OfflineGenerationOutcome.Success).plan.map { d ->
                ParsedDayPlan(
                    date = d.date,
                    dayName = com.example.meal.domain.MealCalendarHelper.bengaliDayName(d.date),
                    weekNumber = (java.time.LocalDate.parse(d.date).dayOfMonth - 1) / 7 + 1,
                    mealType = if (d.kind == com.example.meal.domain.offline.DayKind.BHORTA) "bhorta_day" else "normal",
                    breakfastBaseItem = "",
                    breakfastItemIds = listOf(d.breakfast.id),
                    lunchBaseItem = "",
                    lunchVegetableIds = listOfNotNull(d.lunch.fry?.id),
                    lunchCurryIds = d.lunch.main.map { it.id },
                    lunchBhortaIds = d.lunch.bhortas.map { it.id },
                    lunchDalIncluded = d.lunch.dal != null,
                    lunchSaladIds = listOfNotNull(d.lunch.salad?.id),
                    lunchExtraIds = emptyList(),
                    dinnerBaseItem = "",
                    dinnerItemIds = listOfNotNull(d.dinner?.id)
                )
            }

            val result = com.example.meal.domain.GroceryAggregator.aggregate(
                days = days,
                allFoods = foods,
                recipeIngredients = recipeIngredients,
                servings = 4
            )
            assertTrue(
                "Seed $seed had missing recipes: ${result.missingRecipeDishes.map { it.foodItem.name }}",
                result.missingRecipeDishes.isEmpty()
            )

            val byName = result.items.associateBy { it.itemName }
            val onionG = toBaseGrams(byName["পেয়াজ"])
            val garlicG = toBaseGrams(byName["রসুন"])
            val gingerG = toBaseGrams(byName["আদা"])
            val cuminG = toBaseGrams(byName["জিরা"])
            val corianderG = toBaseGrams(byName["ধনে গুড়া"])
            val turmericG = toBaseGrams(byName["হলুদ"])
            val oilMl = toBaseGrams(byName["সয়াবিন তেল"])
            val sugarG = toBaseGrams(byName["চিনি"])
            val saltG = toBaseGrams(byName["লবণ"])
            val masoorDalG = toBaseGrams(byName["মসুর ডাল"])
            val potatoG = toBaseGrams(byName["আলু"])

            assertTrue("Seed $seed onion=${onionG}g exceeds 6000g", onionG in 3000.0..6000.0)
            assertTrue("Seed $seed garlic=${garlicG}g exceeds 2000g", garlicG <= 2000.0)
            assertTrue("Seed $seed ginger=${gingerG}g exceeds 500g", gingerG <= 500.0)
            assertTrue("Seed $seed cumin=${cuminG}g exceeds 500g", cuminG <= 500.0)
            assertTrue("Seed $seed coriander=${corianderG}g exceeds 100g", corianderG <= 100.0)
            assertTrue("Seed $seed turmeric=${turmericG}g exceeds 500g", turmericG <= 500.0)
            assertTrue("Seed $seed oil=${oilMl}ml exceeds 5000ml", oilMl <= 5000.0)
            assertTrue("Seed $seed sugar=${sugarG}g exceeds 1000g", sugarG <= 1000.0)
            assertTrue("Seed $seed salt=${saltG}g exceeds 2000g", saltG <= 2000.0)
            assertTrue("Seed $seed masoorDal=${masoorDalG}g exceeds 500g", masoorDalG <= 500.0)
            assertTrue("Seed $seed potato=${potatoG}g exceeds 5000g", potatoG <= 5000.0)
        }
    }

    @Test
    fun `existing 85-item database backfills missing recipes and calibrates untouched legacy defaults while preserving custom edits`() = runTest {
        MealDatabaseSeeder.ensureSeeded(db)
        val foodDao = db.foodDao()
        val foods = foodDao.getAllFoodItemsSync()
        val beef = foods.first { it.name == "গরুর মাংস" }
        val redSpinach = foods.first { it.name == "লালশাক" }
        val potatoEgg = foods.first { it.name == "ডিম" }

        // Simulate older uncalibrated beef recipe + deleted redSpinach recipe + user-customized ডিম recipe
        foodDao.deleteIngredientsForFood(beef.id)
        foodDao.deleteIngredientsForFood(redSpinach.id)
        foodDao.deleteIngredientsForFood(potatoEgg.id)

        suspend fun ingId(name: String, cat: String, unit: String): Long {
            return foodDao.findIngredientByName(name)?.id
                ?: foodDao.insertIngredient(com.example.meal.data.model.IngredientEntity(name = name, category = cat, defaultUnit = unit))
        }

        // Legacy uncalibrated গরুর মাংস
        listOf(
            Triple("গরুর মাংস", "মাংস", 1.0 to "কেজি"),
            Triple("পেয়াজ", "মসলা", 250.0 to "গ্রাম"),
            Triple("আদা", "মসলা", 30.0 to "গ্রাম"),
            Triple("রসুন", "মসলা", 30.0 to "গ্রাম"),
            Triple("জিরা", "মসলা", 15.0 to "গ্রাম"),
            Triple("হলুদ", "মসলা", 10.0 to "গ্রাম"),
            Triple("সয়াবিন তেল", "তেল-চিনি-লবণ", 80.0 to "মিলি"),
            Triple("লবণ", "তেল-চিনি-লবণ", 12.0 to "গ্রাম")
        ).forEach { (n, c, q) ->
            foodDao.insertFoodItemIngredient(
                com.example.meal.data.model.FoodItemIngredientEntity(
                    foodItemId = beef.id,
                    ingredientId = ingId(n, c, q.second),
                    quantity = q.first,
                    unit = q.second
                )
            )
        }

        // Custom edited ডিম recipe (e.g., 77g onion)
        foodDao.insertFoodItemIngredient(
            com.example.meal.data.model.FoodItemIngredientEntity(
                foodItemId = potatoEgg.id,
                ingredientId = ingId("পেয়াজ", "মসলা", "গ্রাম"),
                quantity = 77.0,
                unit = "গ্রাম"
            )
        )

        // Run ensureSeeded again as happens on app startup
        MealDatabaseSeeder.ensureSeeded(db)

        val recipesAfter = foodDao.getAllRecipeIngredientsSync()
        val beefAfter = recipesAfter.filter { it.foodItemId == beef.id }
        val redSpinachAfter = recipesAfter.filter { it.foodItemId == redSpinach.id }
        val eggAfter = recipesAfter.filter { it.foodItemId == potatoEgg.id }

        // Untouched legacy beef got calibrated (পেয়াজ = 140g)
        assertEquals(140.0, beefAfter.first { it.ingredientName == "পেয়াজ" }.quantity, 0.001)
        // Missing redSpinach got backfilled
        assertTrue(redSpinachAfter.any { it.ingredientName == "লালশাক" })
        // Custom user edit on ডিম was preserved (77g onion)
        assertEquals(1, eggAfter.size)
        assertEquals(77.0, eggAfter[0].quantity, 0.001)
    }

    private fun buildValidPlanJsonFromSeeded(foods: List<FoodItemEntity>, month: Int, year: Int): String {
        val vegItems = foods.filter {
            it.foodType == FoodType.VEGETABLE_FRY &&
                it.name != "শিম" &&
                it.name != "পটল ভাজি" &&
                it.name != "মিষ্টি কুমড়া ভাজি" &&
                it.name != "পাতাকপি-ডাল ভাজি" &&
                it.name != "ফুলকপি-আলু ভাজি" &&
                !it.isSkinFry
        }
        val lunchVegPool = vegItems.take(4)
        val curryPool = foods.filter {
            it.foodType == FoodType.CURRY &&
                it.isVegetarian &&
                !it.isDal &&
                it.name != "শিম" &&
                it.name != "মিষ্টি কুমড়া" &&
                it.name != "ফুলকপি" &&
                "পালং" !in it.name &&
                "টমেটো" !in it.name
        }
        val fishList = foods.filter { it.foodType == FoodType.FISH }
        val meatList = foods.filter { it.containsMeat && !it.isSkinFry }
        val eggProtein = foods.first { it.name == "ডিম" }
        val bhortaPool = foods.filter { it.isBhorta && !it.containsFish }
        val bhortaDinnerCurry = foods.first { it.name == "মিষ্টি কুমড়া" }
        val reservedNames = (lunchVegPool + curryPool + listOf(bhortaDinnerCurry)).map { it.name }.toSet()
        val breakfastPool = foods.filter {
            (it.foodType == FoodType.BREAKFAST_SHORT || it.foodType == FoodType.BREAKFAST_SPECIAL) &&
                !it.containsEgg &&
                !it.isDal &&
                it.name !in reservedNames
        }
        val dates = MealCalendarHelper.allDatesInMonth(month, year)

        val daysArray = JSONArray()
        dates.forEachIndexed { idx, date ->
            val b = breakfastPool[idx % breakfastPool.size].id
            val isBhorta = idx == 4
            val obj = if (isBhorta) {
                JSONObject().apply {
                    put("date", date)
                    put("dayName", MealCalendarHelper.bengaliDayName(date))
                    put("mealType", "bhorta_day")
                    put("breakfast", JSONObject().apply {
                        put("foodItemIds", JSONArray(listOf(b)))
                    })
                    put("lunch", JSONObject().apply {
                        put("vegetableItemIds", JSONArray())
                        put("curryItemIds", JSONArray())
                        put("bhortaItemIds", JSONArray(bhortaPool.take(2).map { it.id }))
                        put("dalIncluded", true)
                        put("saladItemIds", JSONArray())
                        put("extraItemIds", JSONArray())
                    })
                    put("dinner", JSONObject().apply {
                        put("foodItemIds", JSONArray(listOf(bhortaDinnerCurry.id)))
                    })
                }
            } else {
                val v = lunchVegPool[idx % lunchVegPool.size].id
                val c = curryPool[idx % curryPool.size].id
                val curryIds = when (idx % 3) {
                    0 -> listOf(c, fishList[(idx / 3) % fishList.size].id)
                    1 -> listOf(meatList[(idx / 3) % meatList.size].id)
                    else -> listOf(c, eggProtein.id)
                }
                JSONObject().apply {
                    put("date", date)
                    put("dayName", MealCalendarHelper.bengaliDayName(date))
                    put("mealType", "normal")
                    put("breakfast", JSONObject().apply {
                        put("foodItemIds", JSONArray(listOf(b)))
                    })
                    put("lunch", JSONObject().apply {
                        put("vegetableItemIds", JSONArray(listOf(v)))
                        put("curryItemIds", JSONArray(curryIds))
                        put("bhortaItemIds", JSONArray())
                        put("dalIncluded", idx % 2 == 0)
                        put("saladItemIds", JSONArray())
                        put("extraItemIds", JSONArray())
                    })
                    put("dinner", JSONObject().apply {
                        put("foodItemIds", JSONArray())
                    })
                }
            }
            daysArray.put(obj)
        }
        return JSONObject().put("days", daysArray).toString()
    }

    private class FakeGeminiService : GeminiApiService {
        var nextHttpCode: Int = 200
        var nextGenerateJson: String = "{\"ok\": true}"
        val responseQueue: ArrayDeque<String> = ArrayDeque()
        var lastPrompt: String? = null

        override suspend fun listModels(apiKey: String): Response<GeminiModelsResponse> {
            return Response.success(
                GeminiModelsResponse(
                    models = listOf(
                        GeminiModelInfo("models/gemini-2.5-flash", "Gemini 2.5 Flash", supportedGenerationMethods = listOf("generateContent"))
                    )
                )
            )
        }

        override suspend fun generateContent(
            model: String,
            apiKey: String,
            body: GeminiGenerateRequest
        ): Response<GeminiGenerateResponse> {
            lastPrompt = body.contents.firstOrNull()?.parts?.firstOrNull()?.text
            if (nextHttpCode != 200) {
                return Response.error(
                    nextHttpCode,
                    "{\"error\":{\"message\":\"API_KEY_INVALID $apiKey\"}}".toResponseBody("application/json".toMediaType())
                )
            }
            val payload = if (responseQueue.isNotEmpty()) responseQueue.removeFirst() else nextGenerateJson
            return Response.success(
                GeminiGenerateResponse(
                    candidates = listOf(
                        GeminiCandidate(
                            content = GeminiContent(parts = listOf(GeminiPart(payload)))
                        )
                    )
                )
            )
        }
    }
}
