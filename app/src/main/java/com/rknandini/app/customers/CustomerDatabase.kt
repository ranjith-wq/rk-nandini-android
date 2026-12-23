package com.rknandini.app.customers

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class CustomerDatabase(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_CUSTOMERS (
                $COLUMN_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COLUMN_NAME TEXT NOT NULL,
                $COLUMN_MOBILE TEXT NOT NULL,
                $COLUMN_TYPE TEXT NOT NULL,
                $COLUMN_APARTMENT TEXT,
                $COLUMN_FLAT TEXT,
                $COLUMN_ADDRESS TEXT,
                $COLUMN_ACTIVE INTEGER NOT NULL DEFAULT 1
            )
            """.trimIndent()
        )
        createSubscriptionsTable(db)
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        if (oldVersion < 2 && newVersion >= 2) {
            createLegacySubscriptionsTable(db)
        }
        if (oldVersion < 3 && newVersion >= 3) {
            createSubscriptionsTable(db)
            migrateFamilySubscriptions(db)
        }
    }

    private fun createLegacySubscriptionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_LEGACY_SUBSCRIPTIONS (
                $COLUMN_SUBSCRIPTION_CUSTOMER_ID INTEGER NOT NULL,
                $COLUMN_SUBSCRIPTION_FAMILY TEXT NOT NULL,
                PRIMARY KEY (
                    $COLUMN_SUBSCRIPTION_CUSTOMER_ID,
                    $COLUMN_SUBSCRIPTION_FAMILY
                ),
                FOREIGN KEY ($COLUMN_SUBSCRIPTION_CUSTOMER_ID)
                    REFERENCES $TABLE_CUSTOMERS($COLUMN_ID)
                    ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun createSubscriptionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLE_SUBSCRIPTIONS (
                $COLUMN_SUBSCRIPTION_CUSTOMER_ID INTEGER NOT NULL,
                $COLUMN_SUBSCRIPTION_FAMILY TEXT NOT NULL,
                $COLUMN_SUBSCRIPTION_PRODUCT_ID TEXT NOT NULL,
                PRIMARY KEY (
                    $COLUMN_SUBSCRIPTION_CUSTOMER_ID,
                    $COLUMN_SUBSCRIPTION_PRODUCT_ID
                ),
                FOREIGN KEY ($COLUMN_SUBSCRIPTION_CUSTOMER_ID)
                    REFERENCES $TABLE_CUSTOMERS($COLUMN_ID)
                    ON DELETE CASCADE
            )
            """.trimIndent()
        )
    }

    private fun migrateFamilySubscriptions(db: SQLiteDatabase) {
        db.execSQL(
            """
            INSERT OR IGNORE INTO $TABLE_SUBSCRIPTIONS
                ($COLUMN_SUBSCRIPTION_CUSTOMER_ID,
                 $COLUMN_SUBSCRIPTION_FAMILY,
                 $COLUMN_SUBSCRIPTION_PRODUCT_ID)
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'blue_milk', 'blue500'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'blue_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'blue_milk', 'blue1000'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'blue_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'green_milk', 'green500'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'green_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'orange_milk', 'orange500'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'orange_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'orange_milk', 'orange1000'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'orange_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'purple_milk', 'purple500'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'purple_milk'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'curd', 'curd500'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'curd'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'curd', 'curd1000'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'curd'
            UNION ALL
            SELECT $COLUMN_SUBSCRIPTION_CUSTOMER_ID, 'buttermilk', 'buttermilk200'
                FROM $TABLE_LEGACY_SUBSCRIPTIONS WHERE $COLUMN_SUBSCRIPTION_FAMILY = 'buttermilk'
            """.trimIndent()
        )
    }

    fun insertCustomer(customer: Customer): Long {
        return writableDatabase.insert(
            TABLE_CUSTOMERS,
            null,
            customerValues(customer)
        )
    }

    fun updateCustomer(customer: Customer): Boolean {
        if (customer.customerId <= 0) return false

        val updatedRows = writableDatabase.update(
            TABLE_CUSTOMERS,
            customerValues(customer),
            "$COLUMN_ID = ?",
            arrayOf(customer.customerId.toString())
        )

        return updatedRows > 0
    }

    fun getAllCustomers(): List<Customer> {
        return readableDatabase.query(
            TABLE_CUSTOMERS,
            null,
            null,
            null,
            null,
            null,
            "$COLUMN_NAME COLLATE NOCASE ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursorToCustomer(cursor))
                }
            }
        }
    }

    fun getCustomersByType(type: CustomerType): List<Customer> {
        return readableDatabase.query(
            TABLE_CUSTOMERS,
            null,
            "$COLUMN_TYPE = ?",
            arrayOf(type.name),
            null,
            null,
            "$COLUMN_NAME COLLATE NOCASE ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursorToCustomer(cursor))
                }
            }
        }
    }

    fun getCustomerById(customerId: Long): Customer? {
        if (customerId <= 0) return null

        return readableDatabase.query(
            TABLE_CUSTOMERS,
            null,
            "$COLUMN_ID = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) cursorToCustomer(cursor) else null
        }
    }

    fun setCustomerActive(customerId: Long, isActive: Boolean): Boolean {
        if (customerId <= 0) return false

        val values = ContentValues().apply {
            put(COLUMN_ACTIVE, if (isActive) 1 else 0)
        }

        return writableDatabase.update(
            TABLE_CUSTOMERS,
            values,
            "$COLUMN_ID = ?",
            arrayOf(customerId.toString())
        ) > 0
    }

    fun getCustomerSubscriptions(customerId: Long): Set<String> {
        require(customerId > 0) { "Invalid customer ID." }

        val subscriptions = mutableSetOf<String>()

        readableDatabase.query(
            TABLE_SUBSCRIPTIONS,
            arrayOf(COLUMN_SUBSCRIPTION_PRODUCT_ID),
            "$COLUMN_SUBSCRIPTION_CUSTOMER_ID = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            COLUMN_SUBSCRIPTION_PRODUCT_ID
        ).use { cursor ->
            while (cursor.moveToNext()) {
                subscriptions.add(cursor.getString(0))
            }
        }

        return subscriptions
    }

    fun setCustomerSubscriptions(
        customerId: Long,
        productIds: Set<String>
    ) {
        require(customerId > 0) { "Invalid customer ID." }
        require(productIds.all { it in PRODUCT_FAMILY_BY_ID.keys }) {
            "Invalid product selection."
        }

        val db = writableDatabase
        db.beginTransaction()

        try {
            db.query(
                TABLE_CUSTOMERS,
                arrayOf(COLUMN_ID),
                "$COLUMN_ID = ?",
                arrayOf(customerId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                require(cursor.moveToFirst()) { "Customer not found." }
            }

            db.delete(
                TABLE_SUBSCRIPTIONS,
                "$COLUMN_SUBSCRIPTION_CUSTOMER_ID = ?",
                arrayOf(customerId.toString())
            )

            productIds.forEach { productId ->
                val values = ContentValues().apply {
                    put(COLUMN_SUBSCRIPTION_CUSTOMER_ID, customerId)
                    put(
                        COLUMN_SUBSCRIPTION_FAMILY,
                        PRODUCT_FAMILY_BY_ID.getValue(productId)
                    )
                    put(COLUMN_SUBSCRIPTION_PRODUCT_ID, productId)
                }
                db.insertOrThrow(TABLE_SUBSCRIPTIONS, null, values)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun customerValues(customer: Customer): ContentValues {
        return ContentValues().apply {
            put(COLUMN_NAME, customer.name.trim())
            put(COLUMN_MOBILE, customer.mobile.trim())
            put(COLUMN_TYPE, customer.type.name)
            put(COLUMN_APARTMENT, customer.apartmentName?.trim())
            put(COLUMN_FLAT, customer.flatNumber?.trim())
            put(COLUMN_ADDRESS, customer.address?.trim())
            put(COLUMN_ACTIVE, if (customer.isActive) 1 else 0)
        }
    }

    private fun cursorToCustomer(cursor: Cursor): Customer {
        return Customer(
            customerId = cursor.getLong(cursor.getColumnIndexOrThrow(COLUMN_ID)),
            name = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_NAME)),
            mobile = cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_MOBILE)),
            type = CustomerType.valueOf(
                cursor.getString(cursor.getColumnIndexOrThrow(COLUMN_TYPE))
            ),
            apartmentName = cursor.getString(
                cursor.getColumnIndexOrThrow(COLUMN_APARTMENT)
            ),
            flatNumber = cursor.getString(
                cursor.getColumnIndexOrThrow(COLUMN_FLAT)
            ),
            address = cursor.getString(
                cursor.getColumnIndexOrThrow(COLUMN_ADDRESS)
            ),
            isActive = cursor.getInt(
                cursor.getColumnIndexOrThrow(COLUMN_ACTIVE)
            ) == 1
        )
    }

    companion object {
        private const val DATABASE_NAME = "rk_nandini_customers.db"
        private const val DATABASE_VERSION = 3

        private const val TABLE_CUSTOMERS = "customers"
        private const val TABLE_LEGACY_SUBSCRIPTIONS = "customer_subscriptions"
        private const val TABLE_SUBSCRIPTIONS = "customer_subscription_products"
        private const val COLUMN_SUBSCRIPTION_CUSTOMER_ID = "customer_id"
        private const val COLUMN_SUBSCRIPTION_FAMILY = "product_family"
        private const val COLUMN_SUBSCRIPTION_PRODUCT_ID = "product_id"
        private val PRODUCT_FAMILY_BY_ID = mapOf(
            "blue500" to "blue_milk",
            "blue1000" to "blue_milk",
            "green500" to "green_milk",
            "orange500" to "orange_milk",
            "orange1000" to "orange_milk",
            "purple500" to "purple_milk",
            "curd500" to "curd",
            "curd1000" to "curd",
            "buttermilk200" to "buttermilk",
            "milk180" to "small_milk"
        )


        private const val COLUMN_ID = "customer_id"
        private const val COLUMN_NAME = "name"
        private const val COLUMN_MOBILE = "mobile"
        private const val COLUMN_TYPE = "customer_type"
        private const val COLUMN_APARTMENT = "apartment_name"
        private const val COLUMN_FLAT = "flat_number"
        private const val COLUMN_ADDRESS = "address"
        private const val COLUMN_ACTIVE = "is_active"
    }
}
