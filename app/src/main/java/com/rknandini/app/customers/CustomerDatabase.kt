package com.rknandini.app.customers

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.rknandini.app.orders.PaymentStatus
import com.rknandini.app.orders.OrderStatus
import com.rknandini.app.orders.OrderItem
import com.rknandini.app.orders.Order
import com.rknandini.app.orders.WalletBalance
import com.rknandini.app.orders.WalletTransaction
import com.rknandini.app.orders.WalletTransactionType
import com.rknandini.app.orders.WalletSourceType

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
        createOrderTables(db)
        createWalletTransactionsTable(db)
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
        if (oldVersion < 4 && newVersion >= 4) {
            createOrderTables(db)
            createWalletTransactionsTable(db)
        }
    }

    private fun createOrderTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS orders (
                order_id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                order_date TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN (
                        'PENDING', 'CONFIRMED', 'PARTIALLY_DELIVERED',
                        'DELIVERED', 'CANCELLED'
                    )),
                payment_status TEXT NOT NULL DEFAULT 'UNCONFIRMED'
                    CHECK (payment_status IN (
                        'UNCONFIRMED', 'PENDING', 'PAID', 'FAILED', 'REFUNDED'
                    )),
                total_amount INTEGER NOT NULL DEFAULT 0
                    CHECK (total_amount >= 0),
                created_at TEXT NOT NULL,
                FOREIGN KEY (customer_id)
                    REFERENCES customers(customer_id)
                    ON DELETE RESTRICT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS order_items (
                order_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id INTEGER NOT NULL,
                product_id TEXT NOT NULL,
                product_name TEXT NOT NULL,
                pack_size TEXT NOT NULL,
                unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
                quantity INTEGER NOT NULL CHECK (quantity > 0),
                delivered_quantity INTEGER NOT NULL DEFAULT 0
                    CHECK (
                        delivered_quantity >= 0
                        AND delivered_quantity <= quantity
                    ),
                line_total INTEGER NOT NULL CHECK (line_total >= 0),
                FOREIGN KEY (order_id)
                    REFERENCES orders(order_id)
                    ON DELETE CASCADE
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_orders_customer_date
            ON orders(customer_id, order_date)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_order_items_order
            ON order_items(order_id)
            """.trimIndent()
        )
    }

    private fun createWalletTransactionsTable(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS wallet_transactions (
                transaction_id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                transaction_type TEXT NOT NULL
                    CHECK (transaction_type IN ('CREDIT', 'DEBIT')),
                tokens INTEGER NOT NULL CHECK (tokens > 0),
                source_type TEXT NOT NULL
                    CHECK (source_type IN ('OPENING', 'DELIVERY', 'ADJUSTMENT')),
                source_id INTEGER,
                idempotency_key TEXT NOT NULL UNIQUE,
                note TEXT,
                created_at TEXT NOT NULL,
                FOREIGN KEY (customer_id)
                    REFERENCES customers(customer_id)
                    ON DELETE RESTRICT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_wallet_customer_date
            ON wallet_transactions(customer_id, created_at)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS wallet_transactions_no_update
            BEFORE UPDATE ON wallet_transactions
            BEGIN
                SELECT RAISE(ABORT, 'Wallet ledger entries cannot be updated');
            END
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TRIGGER IF NOT EXISTS wallet_transactions_no_delete
            BEFORE DELETE ON wallet_transactions
            BEGIN
                SELECT RAISE(ABORT, 'Wallet ledger entries cannot be deleted');
            END
            """.trimIndent()
        )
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


    fun createOrder(order: Order): Long {
        require(order.customerId > 0) { "Invalid customer ID." }
        require(order.orderId == 0L) { "New order must not have an existing ID." }
        require(order.items.isNotEmpty()) { "Order must contain at least one item." }
        require(order.orderDate.isNotBlank()) { "Order date is required." }
        require(order.createdAt.isNotBlank()) { "Creation timestamp is required." }
        require(order.totalAmount >= 0L) { "Invalid order total." }
        require(order.status == OrderStatus.PENDING) {
            "New orders must start as PENDING."
        }
        require(order.paymentStatus == PaymentStatus.UNCONFIRMED) {
            "New orders must start as UNCONFIRMED."
        }

        var calculatedTotal = 0L

        order.items.forEach { item ->
            require(item.productId.isNotBlank()) { "Product ID is required." }
            require(item.productName.isNotBlank()) { "Product name is required." }
            require(item.packSize.isNotBlank()) { "Pack size is required." }
            require(item.unitPrice >= 0L) { "Invalid unit price." }
            require(item.quantity > 0) { "Quantity must be positive." }
            require(item.deliveredQuantity == 0) {
                "New order items cannot have delivered quantities."
            }

            val expectedLineTotal = Math.multiplyExact(
                item.unitPrice,
                item.quantity.toLong()
            )
            require(item.lineTotal == expectedLineTotal) {
                "Order item total does not match its quantity and price."
            }

            calculatedTotal = Math.addExact(calculatedTotal, item.lineTotal)
        }

        require(calculatedTotal == order.totalAmount) {
            "Order total does not match its items."
        }

        val db = writableDatabase
        var newOrderId = -1L

        db.beginTransaction()
        try {
            val customerIsActive = db.query(
                TABLE_CUSTOMERS,
                arrayOf(COLUMN_ID),
                "$COLUMN_ID = ? AND $COLUMN_ACTIVE = 1",
                arrayOf(order.customerId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                cursor.moveToFirst()
            }

            require(customerIsActive) { "Customer does not exist or is inactive." }

            val orderValues = ContentValues().apply {
                put("customer_id", order.customerId)
                put("order_date", order.orderDate)
                put("status", order.status.name)
                put("payment_status", order.paymentStatus.name)
                put("total_amount", order.totalAmount)
                put("created_at", order.createdAt)
            }

            newOrderId = db.insertOrThrow("orders", null, orderValues)

            order.items.forEach { item ->
                val itemValues = ContentValues().apply {
                    put("order_id", newOrderId)
                    put("product_id", item.productId)
                    put("product_name", item.productName)
                    put("pack_size", item.packSize)
                    put("unit_price", item.unitPrice)
                    put("quantity", item.quantity)
                    put("delivered_quantity", 0)
                    put("line_total", item.lineTotal)
                }

                db.insertOrThrow("order_items", null, itemValues)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return newOrderId
    }

    fun getCustomerOrders(customerId: Long): List<Order> {
        require(customerId > 0) { "Invalid customer ID." }

        val db = readableDatabase
        val result = mutableListOf<Order>()

        db.query(
            "orders",
            null,
            "customer_id = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            "order_date DESC, order_id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val orderId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("order_id")
                )

                result.add(
                    Order(
                        orderId = orderId,
                        customerId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("customer_id")
                        ),
                        orderDate = cursor.getString(
                            cursor.getColumnIndexOrThrow("order_date")
                        ),
                        status = OrderStatus.valueOf(
                            cursor.getString(cursor.getColumnIndexOrThrow("status"))
                        ),
                        paymentStatus = PaymentStatus.valueOf(
                            cursor.getString(
                                cursor.getColumnIndexOrThrow("payment_status")
                            )
                        ),
                        totalAmount = cursor.getLong(
                            cursor.getColumnIndexOrThrow("total_amount")
                        ),
                        createdAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("created_at")
                        ),
                        items = getOrderItems(db, orderId)
                    )
                )
            }
        }

        return result
    }

    private fun getOrderItems(
        db: SQLiteDatabase,
        orderId: Long
    ): List<OrderItem> {
        val items = mutableListOf<OrderItem>()

        db.query(
            "order_items",
            null,
            "order_id = ?",
            arrayOf(orderId.toString()),
            null,
            null,
            "order_item_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items.add(
                    OrderItem(
                        orderItemId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("order_item_id")
                        ),
                        orderId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("order_id")
                        ),
                        productId = cursor.getString(
                            cursor.getColumnIndexOrThrow("product_id")
                        ),
                        productName = cursor.getString(
                            cursor.getColumnIndexOrThrow("product_name")
                        ),
                        packSize = cursor.getString(
                            cursor.getColumnIndexOrThrow("pack_size")
                        ),
                        unitPrice = cursor.getLong(
                            cursor.getColumnIndexOrThrow("unit_price")
                        ),
                        quantity = cursor.getInt(
                            cursor.getColumnIndexOrThrow("quantity")
                        ),
                        deliveredQuantity = cursor.getInt(
                            cursor.getColumnIndexOrThrow("delivered_quantity")
                        ),
                        lineTotal = cursor.getLong(
                            cursor.getColumnIndexOrThrow("line_total")
                        )
                    )
                )
            }
        }

        return items
    }

    fun getWalletBalance(customerId: Long): WalletBalance {
        require(customerId > 0) { "Invalid customer ID." }

        val db = readableDatabase
        return db.rawQuery(
            """
            SELECT
                COALESCE(SUM(CASE
                    WHEN transaction_type = 'CREDIT' THEN tokens
                    ELSE 0
                END), 0) AS credit_tokens,
                COALESCE(SUM(CASE
                    WHEN transaction_type = 'DEBIT' THEN tokens
                    ELSE 0
                END), 0) AS debit_tokens
            FROM wallet_transactions
            WHERE customer_id = ?
            """.trimIndent(),
            arrayOf(customerId.toString())
        ).use { cursor ->
            check(cursor.moveToFirst()) { "Unable to read wallet balance." }

            WalletBalance(
                creditTokens = cursor.getLong(
                    cursor.getColumnIndexOrThrow("credit_tokens")
                ),
                debitTokens = cursor.getLong(
                    cursor.getColumnIndexOrThrow("debit_tokens")
                )
            )
        }
    }

    fun getWalletTransactions(customerId: Long): List<WalletTransaction> {
        require(customerId > 0) { "Invalid customer ID." }

        val db = readableDatabase
        val transactions = mutableListOf<WalletTransaction>()

        db.query(
            "wallet_transactions",
            null,
            "customer_id = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            "created_at DESC, transaction_id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val sourceIdIndex = cursor.getColumnIndexOrThrow("source_id")
                val noteIndex = cursor.getColumnIndexOrThrow("note")

                transactions.add(
                    WalletTransaction(
                        transactionId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("transaction_id")
                        ),
                        customerId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("customer_id")
                        ),
                        type = WalletTransactionType.valueOf(
                            cursor.getString(
                                cursor.getColumnIndexOrThrow("transaction_type")
                            )
                        ),
                        tokens = cursor.getLong(
                            cursor.getColumnIndexOrThrow("tokens")
                        ),
                        sourceType = WalletSourceType.valueOf(
                            cursor.getString(
                                cursor.getColumnIndexOrThrow("source_type")
                            )
                        ),
                        sourceId = if (cursor.isNull(sourceIdIndex)) {
                            null
                        } else {
                            cursor.getLong(sourceIdIndex)
                        },
                        idempotencyKey = cursor.getString(
                            cursor.getColumnIndexOrThrow("idempotency_key")
                        ),
                        note = if (cursor.isNull(noteIndex)) {
                            null
                        } else {
                            cursor.getString(noteIndex)
                        },
                        createdAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("created_at")
                        )
                    )
                )
            }
        }

        return transactions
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
        private const val DATABASE_VERSION = 4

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
