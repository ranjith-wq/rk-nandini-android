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
import com.rknandini.app.orders.ProductWalletBalance
import com.rknandini.app.orders.RechargeRequest
import com.rknandini.app.orders.RechargeRequestItem
import com.rknandini.app.orders.RechargeRequestStatus
import com.rknandini.app.orders.RechargePaymentStatus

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
        createRechargeAndDailyTables(db)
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
        if (oldVersion == 4 && newVersion >= 5) {
            db.execSQL(
                "ALTER TABLE wallet_transactions ADD COLUMN product_id TEXT"
            )
        }
        if (oldVersion < 6 && newVersion >= 6) {
            rebuildWalletTransactionsForV6(db)
            createRechargeAndDailyTables(db)
        }
    }

    private fun rebuildWalletTransactionsForV6(db: SQLiteDatabase) {
        db.execSQL("DROP TABLE IF EXISTS wallet_transactions_v6")
        db.execSQL(
            """
            CREATE TABLE wallet_transactions_v6 (
                transaction_id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                product_id TEXT,
                transaction_type TEXT NOT NULL
                    CHECK (transaction_type IN ('CREDIT', 'DEBIT')),
                tokens INTEGER NOT NULL CHECK (tokens > 0),
                source_type TEXT NOT NULL
                    CHECK (source_type IN ('OPENING', 'DELIVERY', 'ADJUSTMENT', 'RECHARGE')),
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
            INSERT INTO wallet_transactions_v6 (
                transaction_id, customer_id, product_id,
                transaction_type, tokens, source_type,
                source_id, idempotency_key, note, created_at
            )
            SELECT
                transaction_id, customer_id, product_id,
                transaction_type, tokens, source_type,
                source_id, idempotency_key, note, created_at
            FROM wallet_transactions
            """.trimIndent()
        )

        db.execSQL("DROP TABLE wallet_transactions")
        db.execSQL(
            "ALTER TABLE wallet_transactions_v6 RENAME TO wallet_transactions"
        )

        // Recreate index and immutable-ledger triggers.
        createWalletTransactionsTable(db)
    }

    private fun createRechargeAndDailyTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recharge_requests (
                request_id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'SUBMITTED'
                    CHECK (status IN (
                        'SUBMITTED', 'APPROVED', 'PAYMENT_PENDING',
                        'PAID', 'ALLOCATED', 'REJECTED', 'CANCELLED'
                    )),
                payment_status TEXT NOT NULL DEFAULT 'PENDING'
                    CHECK (payment_status IN (
                        'PENDING', 'CONFIRMED', 'FAILED', 'REFUNDED'
                    )),
                idempotency_key TEXT NOT NULL UNIQUE,
                created_at TEXT NOT NULL,
                payment_confirmed_at TEXT,
                allocated_at TEXT,
                FOREIGN KEY (customer_id)
                    REFERENCES customers(customer_id)
                    ON DELETE RESTRICT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS recharge_request_items (
                request_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                request_id INTEGER NOT NULL,
                product_id TEXT NOT NULL,
                product_name TEXT NOT NULL,
                pack_size TEXT NOT NULL,
                unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
                requested_tokens INTEGER NOT NULL CHECK (requested_tokens > 0),
                allocated_tokens INTEGER NOT NULL DEFAULT 0
                    CHECK (allocated_tokens >= 0),
                FOREIGN KEY (request_id)
                    REFERENCES recharge_requests(request_id)
                    ON DELETE RESTRICT,
                UNIQUE (request_id, product_id)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_recharge_customer_created
            ON recharge_requests(customer_id, created_at)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS customer_daily_consumption (
                customer_id INTEGER NOT NULL,
                product_id TEXT NOT NULL,
                daily_quantity INTEGER NOT NULL CHECK (daily_quantity > 0),
                selected_days TEXT NOT NULL,
                is_active INTEGER NOT NULL DEFAULT 1
                    CHECK (is_active IN (0, 1)),
                updated_at TEXT NOT NULL,
                PRIMARY KEY (customer_id, product_id),
                FOREIGN KEY (customer_id)
                    REFERENCES customers(customer_id)
                    ON DELETE CASCADE
            )
            """.trimIndent()
        )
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
                product_id TEXT,
                transaction_type TEXT NOT NULL
                    CHECK (transaction_type IN ('CREDIT', 'DEBIT')),
                tokens INTEGER NOT NULL CHECK (tokens > 0),
                source_type TEXT NOT NULL
                    CHECK (source_type IN ('OPENING', 'DELIVERY', 'ADJUSTMENT', 'RECHARGE')),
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


    fun submitRechargeRequest(
        customerId: Long,
        items: List<RechargeRequestItem>,
        idempotencyKey: String,
        createdAt: String
    ): Long {
        require(customerId > 0) { "Invalid customer ID." }
        require(items.isNotEmpty()) { "Recharge request must contain items." }
        require(idempotencyKey.isNotBlank()) { "Idempotency key is required." }
        require(createdAt.isNotBlank()) { "Creation timestamp is required." }
        require(items.all { it.productId in PRODUCT_FAMILY_BY_ID }) {
            "Invalid recharge product."
        }
        require(items.map { it.productId }.distinct().size == items.size) {
            "Duplicate products are not allowed in one recharge request."
        }

        items.forEach { item ->
            require(item.productName.isNotBlank()) { "Product name is required." }
            require(item.packSize.isNotBlank()) { "Pack size is required." }
            require(item.unitPrice >= 0L) { "Invalid product price." }
            require(item.requestedTokens > 0L) { "Requested tokens must be positive." }
            require(item.allocatedTokens == 0L) {
                "Customers cannot allocate their own tokens."
            }
        }

        val db = writableDatabase
        var newRequestId = -1L

        db.beginTransaction()
        try {
            val customerIsActive = db.query(
                TABLE_CUSTOMERS,
                arrayOf(COLUMN_ID),
                "$COLUMN_ID = ? AND $COLUMN_ACTIVE = 1",
                arrayOf(customerId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                cursor.moveToFirst()
            }

            require(customerIsActive) {
                "Customer does not exist or is inactive."
            }

            val requestValues = ContentValues().apply {
                put("customer_id", customerId)
                put("idempotency_key", idempotencyKey)
                put("created_at", createdAt)
            }

            newRequestId = db.insertOrThrow(
                "recharge_requests",
                null,
                requestValues
            )

            items.forEach { item ->
                val itemValues = ContentValues().apply {
                    put("request_id", newRequestId)
                    put("product_id", item.productId)
                    put("product_name", item.productName)
                    put("pack_size", item.packSize)
                    put("unit_price", item.unitPrice)
                    put("requested_tokens", item.requestedTokens)
                    put("allocated_tokens", 0L)
                }

                db.insertOrThrow(
                    "recharge_request_items",
                    null,
                    itemValues
                )
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return newRequestId
    }


    fun getAllRechargeRequests(): List<RechargeRequest> {
        return getAllCustomers()
            .flatMap { customer -> getCustomerRechargeRequests(customer.customerId) }
            .sortedByDescending { it.createdAt }
    }

    fun approveRechargeRequest(requestId: Long) {
        require(requestId > 0L) { "Invalid recharge request ID." }

        val values = ContentValues().apply {
            put("status", RechargeRequestStatus.APPROVED.name)
        }

        val updated = writableDatabase.update(
            "recharge_requests",
            values,
            "request_id = ? AND status = 'SUBMITTED' AND payment_status = 'PENDING'",
            arrayOf(requestId.toString())
        )

        check(updated == 1) {
            "Recharge request is not awaiting approval."
        }
    }

    fun confirmRechargePayment(requestId: Long, confirmedAt: String) {
        require(requestId > 0L) { "Invalid recharge request ID." }
        require(confirmedAt.isNotBlank()) { "Payment confirmation timestamp is required." }

        val values = ContentValues().apply {
            put("status", RechargeRequestStatus.PAID.name)
            put("payment_status", RechargePaymentStatus.CONFIRMED.name)
            put("payment_confirmed_at", confirmedAt)
        }

        val updated = writableDatabase.update(
            "recharge_requests",
            values,
            """request_id = ?
                AND status IN ('APPROVED', 'PAYMENT_PENDING')
                AND payment_status = 'PENDING'""".trimIndent(),
            arrayOf(requestId.toString())
        )

        check(updated == 1) {
            "Recharge request is not awaiting payment confirmation."
        }
    }

    fun allocateRechargeTokens(
        requestId: Long,
        allocations: Map<String, Long>,
        allocatedAt: String
    ) {
        require(requestId > 0L) { "Invalid recharge request ID." }
        require(allocations.isNotEmpty()) { "Token allocation cannot be empty." }
        require(allocatedAt.isNotBlank()) { "Allocation timestamp is required." }

        val db = writableDatabase
        db.beginTransaction()

        try {
            var customerId = 0L
            var requestStatus = ""
            var paymentStatus = ""

            db.query(
                "recharge_requests",
                arrayOf("customer_id", "status", "payment_status"),
                "request_id = ?",
                arrayOf(requestId.toString()),
                null,
                null,
                null,
                "1"
            ).use { cursor ->
                check(cursor.moveToFirst()) { "Recharge request not found." }

                customerId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("customer_id")
                )
                requestStatus = cursor.getString(
                    cursor.getColumnIndexOrThrow("status")
                )
                paymentStatus = cursor.getString(
                    cursor.getColumnIndexOrThrow("payment_status")
                )
            }

            check(requestStatus == RechargeRequestStatus.PAID.name) {
                "Payment must be confirmed before token allocation."
            }
            check(paymentStatus == RechargePaymentStatus.CONFIRMED.name) {
                "Recharge payment is not confirmed."
            }

            val items = getRechargeRequestItems(db, requestId)
            check(items.isNotEmpty()) { "Recharge request has no items." }

            val expectedProductIds = items.map { it.productId }.toSet()
            require(allocations.keys == expectedProductIds) {
                "Allocation must include every requested product exactly once."
            }

            items.forEach { item ->
                val tokens = allocations.getValue(item.productId)

                require(tokens > 0L && tokens == item.requestedTokens) {
                    "Allocation must match the requested quantity for ${item.productId}."
                }

                val transactionValues = ContentValues().apply {
                    put("customer_id", customerId)
                    put("product_id", item.productId)
                    put("transaction_type", WalletTransactionType.CREDIT.name)
                    put("tokens", tokens)
                    put("source_type", WalletSourceType.RECHARGE.name)
                    put("source_id", requestId)
                    put("idempotency_key", "recharge:$requestId:${item.productId}")
                    put("note", "Recharge token allocation: ${item.productName} ${item.packSize}")
                    put("created_at", allocatedAt)
                }

                db.insertOrThrow(
                    "wallet_transactions",
                    null,
                    transactionValues
                )

                val itemValues = ContentValues().apply {
                    put("allocated_tokens", tokens)
                }

                val updatedItem = db.update(
                    "recharge_request_items",
                    itemValues,
                    "request_id = ? AND product_id = ? AND allocated_tokens = 0",
                    arrayOf(requestId.toString(), item.productId)
                )

                check(updatedItem == 1) {
                    "Recharge item was already allocated or changed."
                }
            }

            val requestValues = ContentValues().apply {
                put("status", RechargeRequestStatus.ALLOCATED.name)
                put("allocated_at", allocatedAt)
            }

            val updatedRequest = db.update(
                "recharge_requests",
                requestValues,
                """request_id = ?
                    AND status = 'PAID'
                    AND payment_status = 'CONFIRMED'""".trimIndent(),
                arrayOf(requestId.toString())
            )

            check(updatedRequest == 1) {
                "Recharge request allocation state changed."
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getCustomerRechargeRequests(customerId: Long): List<RechargeRequest> {
        require(customerId > 0) { "Invalid customer ID." }

        val db = readableDatabase
        val requests = mutableListOf<RechargeRequest>()

        db.query(
            "recharge_requests",
            null,
            "customer_id = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            "created_at DESC, request_id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val requestId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("request_id")
                )

                val paymentConfirmedIndex =
                    cursor.getColumnIndexOrThrow("payment_confirmed_at")
                val allocatedIndex =
                    cursor.getColumnIndexOrThrow("allocated_at")

                requests += RechargeRequest(
                    requestId = requestId,
                    customerId = customerId,
                    status = RechargeRequestStatus.valueOf(
                        cursor.getString(
                            cursor.getColumnIndexOrThrow("status")
                        )
                    ),
                    paymentStatus = RechargePaymentStatus.valueOf(
                        cursor.getString(
                            cursor.getColumnIndexOrThrow("payment_status")
                        )
                    ),
                    idempotencyKey = cursor.getString(
                        cursor.getColumnIndexOrThrow("idempotency_key")
                    ),
                    createdAt = cursor.getString(
                        cursor.getColumnIndexOrThrow("created_at")
                    ),
                    paymentConfirmedAt = if (cursor.isNull(paymentConfirmedIndex)) {
                        null
                    } else {
                        cursor.getString(paymentConfirmedIndex)
                    },
                    allocatedAt = if (cursor.isNull(allocatedIndex)) {
                        null
                    } else {
                        cursor.getString(allocatedIndex)
                    },
                    items = getRechargeRequestItems(db, requestId)
                )
            }
        }

        return requests
    }

    private fun getRechargeRequestItems(
        db: SQLiteDatabase,
        requestId: Long
    ): List<RechargeRequestItem> {
        val items = mutableListOf<RechargeRequestItem>()

        db.query(
            "recharge_request_items",
            null,
            "request_id = ?",
            arrayOf(requestId.toString()),
            null,
            null,
            "request_item_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items += RechargeRequestItem(
                    requestItemId = cursor.getLong(
                        cursor.getColumnIndexOrThrow("request_item_id")
                    ),
                    requestId = requestId,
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
                    requestedTokens = cursor.getLong(
                        cursor.getColumnIndexOrThrow("requested_tokens")
                    ),
                    allocatedTokens = cursor.getLong(
                        cursor.getColumnIndexOrThrow("allocated_tokens")
                    )
                )
            }
        }

        return items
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

    fun getProductWalletBalances(customerId: Long): List<ProductWalletBalance> {
        require(customerId > 0) { "Invalid customer ID." }

        val db = readableDatabase
        val balances = mutableListOf<ProductWalletBalance>()

        db.rawQuery(
            """
            SELECT
                product_id,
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
              AND product_id IS NOT NULL
            GROUP BY product_id
            ORDER BY product_id ASC
            """.trimIndent(),
            arrayOf(customerId.toString())
        ).use { cursor ->
            while (cursor.moveToNext()) {
                balances.add(
                    ProductWalletBalance(
                        productId = cursor.getString(
                            cursor.getColumnIndexOrThrow("product_id")
                        ),
                        creditTokens = cursor.getLong(
                            cursor.getColumnIndexOrThrow("credit_tokens")
                        ),
                        debitTokens = cursor.getLong(
                            cursor.getColumnIndexOrThrow("debit_tokens")
                        )
                    )
                )
            }
        }

        return balances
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
                        productId = if (cursor.isNull(
                            cursor.getColumnIndexOrThrow("product_id")
                        )) {
                            null
                        } else {
                            cursor.getString(
                                cursor.getColumnIndexOrThrow("product_id")
                            )
                        },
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
        private const val DATABASE_VERSION = 6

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
