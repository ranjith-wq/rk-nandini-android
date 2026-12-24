package com.rknandini.app.customers

import com.rknandini.app.customers.Customer
import com.rknandini.app.delivery.DeliveryExecutive
import com.rknandini.app.delivery.DeliveryAssignment
import com.rknandini.app.delivery.DeliveryAssignmentStatus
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
import com.rknandini.app.orders.DailyConsumptionSchedule
import com.rknandini.app.orders.ConsumptionRequest
import com.rknandini.app.orders.ConsumptionRequestItem
import com.rknandini.app.orders.ConsumptionRequestStatus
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
        createConsumptionRequestTables(db)
        createDeliveryTables(db)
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
        if (oldVersion < 7 && newVersion >= 7) {
            createDeliveryTables(db)
        }
        if (oldVersion < 8 && newVersion >= 8) {
            createConsumptionRequestTables(db)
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

    private fun createConsumptionRequestTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS consumption_requests (
                request_id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                status TEXT NOT NULL DEFAULT 'PENDING'
                    CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'CANCELLED')),
                admin_note TEXT,
                created_at TEXT NOT NULL,
                updated_at TEXT NOT NULL,
                reviewed_at TEXT,
                FOREIGN KEY (customer_id) REFERENCES customers(customer_id)
                    ON DELETE RESTRICT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS consumption_request_items (
                request_item_id INTEGER PRIMARY KEY AUTOINCREMENT,
                request_id INTEGER NOT NULL,
                product_id TEXT NOT NULL,
                daily_quantity INTEGER NOT NULL CHECK (daily_quantity > 0),
                selected_days TEXT NOT NULL,
                FOREIGN KEY (request_id) REFERENCES consumption_requests(request_id)
                    ON DELETE CASCADE,
                UNIQUE (request_id, product_id)
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_consumption_requests_status_created
            ON consumption_requests(status, created_at)
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_consumption_requests_customer_created
            ON consumption_requests(customer_id, created_at)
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

    private fun createDeliveryTables(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS delivery_executives (
                executive_id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                mobile TEXT NOT NULL UNIQUE,
                address TEXT,
                is_active INTEGER NOT NULL DEFAULT 1
                    CHECK (is_active IN (0, 1))
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS delivery_assignments (
                assignment_id INTEGER PRIMARY KEY AUTOINCREMENT,
                order_id INTEGER NOT NULL,
                executive_id INTEGER NOT NULL,
                assigned_at TEXT NOT NULL,
                status TEXT NOT NULL DEFAULT 'ASSIGNED'
                    CHECK (status IN (
                        'ASSIGNED', 'COMPLETED', 'REASSIGNED', 'CANCELLED'
                    )),
                FOREIGN KEY (order_id)
                    REFERENCES orders(order_id)
                    ON DELETE RESTRICT,
                FOREIGN KEY (executive_id)
                    REFERENCES delivery_executives(executive_id)
                    ON DELETE RESTRICT
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE UNIQUE INDEX IF NOT EXISTS idx_delivery_one_active_assignment
            ON delivery_assignments(order_id)
            WHERE status = 'ASSIGNED'
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE INDEX IF NOT EXISTS idx_delivery_executive_assignments
            ON delivery_assignments(executive_id, status, assigned_at)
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

    fun createDailyOrderIfNotExists(order: Order): Long? {
        require(order.customerId > 0) { "Invalid customer ID." }
        require(order.orderId == 0L) { "New order must not have an existing ID." }
        require(order.orderDate.isNotBlank()) { "Order date is required." }
        require(order.createdAt.isNotBlank()) { "Creation timestamp is required." }
        require(order.items.isNotEmpty()) { "Order must contain at least one item." }
        require(order.status == OrderStatus.PENDING) {
            "Daily orders must start as PENDING."
        }
        require(order.paymentStatus == PaymentStatus.UNCONFIRMED) {
            "Daily orders must start as UNCONFIRMED."
        }

        var calculatedTotal = 0L
        order.items.forEach { item ->
            require(item.productId.isNotBlank()) { "Product ID is required." }
            require(item.productName.isNotBlank()) { "Product name is required." }
            require(item.packSize.isNotBlank()) { "Pack size is required." }
            require(item.unitPrice >= 0L) { "Invalid unit price." }
            require(item.quantity > 0) { "Quantity must be positive." }
            require(item.deliveredQuantity == 0) {
                "New daily order items cannot have delivered quantities."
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
            ).use { it.moveToFirst() }

            require(customerIsActive) {
                "Customer does not exist or is inactive."
            }

            val alreadyExists = db.query(
                "orders",
                arrayOf("order_id"),
                "customer_id = ? AND order_date = ? AND status != ?",
                arrayOf(
                    order.customerId.toString(),
                    order.orderDate,
                    OrderStatus.CANCELLED.name
                ),
                null,
                null,
                null,
                "1"
            ).use { it.moveToFirst() }

            if (alreadyExists) return null

            val requestedByProduct = order.items
                .groupBy { it.productId }
                .mapValues { (_, items) -> items.sumOf { it.quantity.toLong() } }

            requestedByProduct.forEach { (productId, requestedTokens) ->
                val walletBalance = db.rawQuery(
                    """
                    SELECT COALESCE(SUM(CASE
                        WHEN transaction_type = 'CREDIT' THEN tokens
                        WHEN transaction_type = 'DEBIT' THEN -tokens
                        ELSE 0
                    END), 0)
                    FROM wallet_transactions
                    WHERE customer_id = ? AND product_id = ?
                    """.trimIndent(),
                    arrayOf(order.customerId.toString(), productId)
                ).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getLong(0)
                }

                val outstandingTokens = db.rawQuery(
                    """
                    SELECT COALESCE(SUM(oi.quantity - oi.delivered_quantity), 0)
                    FROM order_items oi
                    INNER JOIN orders o ON o.order_id = oi.order_id
                    WHERE o.customer_id = ?
                      AND oi.product_id = ?
                      AND o.status != ?
                    """.trimIndent(),
                    arrayOf(
                        order.customerId.toString(),
                        productId,
                        OrderStatus.CANCELLED.name
                    )
                ).use { cursor ->
                    cursor.moveToFirst()
                    cursor.getLong(0)
                }

                require(walletBalance >= outstandingTokens + requestedTokens) {
                    "Insufficient uncommitted wallet tokens for product: $productId"
                }
            }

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

    fun confirmOrderDelivery(
        orderId: Long,
        customerId: Long,
        executiveId: Long,
        deliveredQuantities: Map<Long, Int>,
        confirmedAt: String
    ): OrderStatus {
        require(orderId > 0L) { "Invalid order ID." }
        require(customerId > 0L) { "Invalid customer ID." }
        require(executiveId > 0L) { "Invalid executive ID." }
        require(deliveredQuantities.isNotEmpty()) {
            "Delivery quantities are required."
        }
        require(deliveredQuantities.keys.all { it > 0L }) {
            "Invalid order item ID."
        }
        require(confirmedAt.isNotBlank()) {
            "Delivery confirmation timestamp is required."
        }

        val db = writableDatabase
        var resultStatus = OrderStatus.PENDING

        db.beginTransaction()
        try {
            val currentStatus = db.query(
                "orders",
                arrayOf("status"),
                "order_id = ? AND customer_id = ?",
                arrayOf(orderId.toString(), customerId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                check(cursor.moveToFirst()) { "Order not found for this customer." }
                OrderStatus.valueOf(cursor.getString(0))
            }

            check(currentStatus != OrderStatus.CANCELLED) {
                "Cancelled orders cannot be delivered."
            }

            val assignmentId = db.rawQuery(
                """
                SELECT da.assignment_id
                FROM delivery_assignments da
                INNER JOIN delivery_executives de
                    ON de.executive_id = da.executive_id
                WHERE da.order_id = ?
                    AND da.executive_id = ?
                    AND da.status = 'ASSIGNED'
                    AND de.is_active = 1
                """.trimIndent(),
                arrayOf(orderId.toString(), executiveId.toString())
            ).use { cursor ->
                check(cursor.moveToFirst()) {
                    "Only the currently assigned active delivery executive can confirm this order."
                }
                cursor.getLong(0)
            }

            data class ItemState(
                val itemId: Long,
                val productId: String,
                val productName: String,
                val quantity: Int,
                val deliveredQuantity: Int
            )

            val itemStates = mutableMapOf<Long, ItemState>()

            db.query(
                "order_items",
                arrayOf(
                    "order_item_id",
                    "product_id",
                    "product_name",
                    "quantity",
                    "delivered_quantity"
                ),
                "order_id = ?",
                arrayOf(orderId.toString()),
                null,
                null,
                "order_item_id ASC"
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    val item = ItemState(
                        itemId = cursor.getLong(0),
                        productId = cursor.getString(1),
                        productName = cursor.getString(2),
                        quantity = cursor.getInt(3),
                        deliveredQuantity = cursor.getInt(4)
                    )
                    itemStates[item.itemId] = item
                }
            }

            check(itemStates.isNotEmpty()) { "Order has no items." }

            deliveredQuantities.forEach { (itemId, newDeliveredQuantity) ->
                val item = itemStates[itemId]
                    ?: error("Order item does not belong to this order.")

                require(
                    newDeliveredQuantity >= item.deliveredQuantity &&
                    newDeliveredQuantity <= item.quantity
                ) {
                    "Delivered quantity cannot decrease or exceed ordered quantity."
                }

                val additionalDelivered =
                    newDeliveredQuantity - item.deliveredQuantity

                if (additionalDelivered > 0) {
                    val availableTokens = db.rawQuery(
                        """
                        SELECT COALESCE(SUM(
                            CASE
                                WHEN transaction_type = 'CREDIT' THEN tokens
                                ELSE -tokens
                            END
                        ), 0)
                        FROM wallet_transactions
                        WHERE customer_id = ? AND product_id = ?
                        """.trimIndent(),
                        arrayOf(customerId.toString(), item.productId)
                    ).use { cursor ->
                        check(cursor.moveToFirst())
                        cursor.getLong(0)
                    }

                    check(availableTokens >= additionalDelivered.toLong()) {
                        "Insufficient ${item.productName} wallet tokens."
                    }

                    val transactionValues = ContentValues().apply {
                        put("customer_id", customerId)
                        put("product_id", item.productId)
                        put("transaction_type", WalletTransactionType.DEBIT.name)
                        put("tokens", additionalDelivered.toLong())
                        put("source_type", WalletSourceType.DELIVERY.name)
                        put("source_id", orderId)
                        put(
                            "idempotency_key",
                            "delivery:$orderId:$itemId:$newDeliveredQuantity"
                        )
                        put(
                            "note",
                            "Delivered ${item.productName}: $additionalDelivered packet(s)"
                        )
                        put("created_at", confirmedAt)
                    }

                    db.insertOrThrow(
                        "wallet_transactions",
                        null,
                        transactionValues
                    )

                    val itemValues = ContentValues().apply {
                        put("delivered_quantity", newDeliveredQuantity)
                    }

                    val updated = db.update(
                        "order_items",
                        itemValues,
                        """
                        order_item_id = ?
                        AND order_id = ?
                        AND delivered_quantity = ?
                        """.trimIndent(),
                        arrayOf(
                            itemId.toString(),
                            orderId.toString(),
                            item.deliveredQuantity.toString()
                        )
                    )

                    check(updated == 1) {
                        "Order item delivery state changed unexpectedly."
                    }
                }
            }

            var totalItems = 0
            var fullyDeliveredItems = 0
            var hasAnyDelivery = false

            db.query(
                "order_items",
                arrayOf("quantity", "delivered_quantity"),
                "order_id = ?",
                arrayOf(orderId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                while (cursor.moveToNext()) {
                    totalItems++
                    val quantity = cursor.getInt(0)
                    val delivered = cursor.getInt(1)

                    if (delivered > 0) hasAnyDelivery = true
                    if (delivered == quantity) fullyDeliveredItems++
                }
            }

            resultStatus = when {
                totalItems > 0 && fullyDeliveredItems == totalItems ->
                    OrderStatus.DELIVERED
                hasAnyDelivery -> OrderStatus.PARTIALLY_DELIVERED
                else -> currentStatus
            }

            val orderValues = ContentValues().apply {
                put("status", resultStatus.name)
            }

            val updatedOrder = db.update(
                "orders",
                orderValues,
                "order_id = ? AND customer_id = ? AND status != 'CANCELLED'",
                arrayOf(orderId.toString(), customerId.toString())
            )

            check(updatedOrder == 1) {
                "Order status could not be updated."
            }

            if (resultStatus == OrderStatus.DELIVERED) {
                val assignmentValues = ContentValues().apply {
                    put("status", DeliveryAssignmentStatus.COMPLETED.name)
                }

                val updatedAssignment = db.update(
                    "delivery_assignments",
                    assignmentValues,
                    "assignment_id = ? AND status = 'ASSIGNED'",
                    arrayOf(assignmentId.toString())
                )

                check(updatedAssignment == 1) {
                    "Delivery assignment could not be completed."
                }
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return resultStatus
    }

    fun insertDeliveryExecutive(executive: DeliveryExecutive): Long {
        require(executive.name.isNotBlank()) { "Executive name is required." }
        require(executive.mobile.isNotBlank()) { "Executive mobile is required." }

        val values = ContentValues().apply {
            put("name", executive.name.trim())
            put("mobile", executive.mobile.trim())
            put("address", executive.address?.trim()?.takeIf { it.isNotEmpty() })
            put("is_active", if (executive.isActive) 1 else 0)
        }

        return writableDatabase.insertOrThrow(
            "delivery_executives",
            null,
            values
        )
    }

    fun updateDeliveryExecutive(executive: DeliveryExecutive): Boolean {
        if (executive.executiveId <= 0 ||
            executive.name.isBlank() ||
            executive.mobile.isBlank()
        ) return false

        val values = ContentValues().apply {
            put("name", executive.name.trim())
            put("mobile", executive.mobile.trim())
            put("address", executive.address?.trim()?.takeIf { it.isNotEmpty() })
            put("is_active", if (executive.isActive) 1 else 0)
        }

        return writableDatabase.update(
            "delivery_executives",
            values,
            "executive_id = ?",
            arrayOf(executive.executiveId.toString())
        ) == 1
    }

    fun getAllDeliveryExecutives(): List<DeliveryExecutive> {
        return queryDeliveryExecutives(activeOnly = false)
    }

    fun getActiveDeliveryExecutives(): List<DeliveryExecutive> {
        return queryDeliveryExecutives(activeOnly = true)
    }

    private fun queryDeliveryExecutives(
        activeOnly: Boolean
    ): List<DeliveryExecutive> {
        val selection = if (activeOnly) "is_active = 1" else null

        return readableDatabase.query(
            "delivery_executives",
            null,
            selection,
            null,
            null,
            null,
            "name COLLATE NOCASE ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        DeliveryExecutive(
                            executiveId = cursor.getLong(
                                cursor.getColumnIndexOrThrow("executive_id")
                            ),
                            name = cursor.getString(
                                cursor.getColumnIndexOrThrow("name")
                            ),
                            mobile = cursor.getString(
                                cursor.getColumnIndexOrThrow("mobile")
                            ),
                            address = cursor.getString(
                                cursor.getColumnIndexOrThrow("address")
                            ),
                            isActive = cursor.getInt(
                                cursor.getColumnIndexOrThrow("is_active")
                            ) == 1
                        )
                    )
                }
            }
        }
    }

    fun assignOrderToExecutive(
        orderId: Long,
        executiveId: Long,
        assignedAt: String
    ): Long {
        require(orderId > 0L) { "Invalid order ID." }
        require(executiveId > 0L) { "Invalid executive ID." }
        require(assignedAt.isNotBlank()) { "Assignment timestamp is required." }

        val db = writableDatabase
        var assignmentId = -1L

        db.beginTransaction()
        try {
            val orderStatus = db.query(
                "orders",
                arrayOf("status"),
                "order_id = ?",
                arrayOf(orderId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                check(cursor.moveToFirst()) { "Order not found." }
                OrderStatus.valueOf(cursor.getString(0))
            }

            check(
                orderStatus != OrderStatus.DELIVERED &&
                orderStatus != OrderStatus.CANCELLED
            ) { "This order cannot be assigned." }

            val executiveActive = db.query(
                "delivery_executives",
                arrayOf("is_active"),
                "executive_id = ?",
                arrayOf(executiveId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                cursor.moveToFirst() && cursor.getInt(0) == 1
            }

            check(executiveActive) { "Active delivery executive not found." }

            val currentAssignment = db.query(
                "delivery_assignments",
                arrayOf("assignment_id", "executive_id"),
                "order_id = ? AND status = 'ASSIGNED'",
                arrayOf(orderId.toString()),
                null,
                null,
                null
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getLong(0) to cursor.getLong(1)
                } else {
                    null
                }
            }

            if (currentAssignment?.second == executiveId) {
                assignmentId = currentAssignment.first
                db.setTransactionSuccessful()
                return assignmentId
            }

            if (currentAssignment != null) {
                val changed = db.update(
                    "delivery_assignments",
                    ContentValues().apply {
                        put("status", DeliveryAssignmentStatus.REASSIGNED.name)
                    },
                    "assignment_id = ? AND status = 'ASSIGNED'",
                    arrayOf(currentAssignment.first.toString())
                )
                check(changed == 1) { "Previous assignment could not be updated." }
            }

            val values = ContentValues().apply {
                put("order_id", orderId)
                put("executive_id", executiveId)
                put("assigned_at", assignedAt.trim())
                put("status", DeliveryAssignmentStatus.ASSIGNED.name)
            }

            assignmentId = db.insertOrThrow(
                "delivery_assignments",
                null,
                values
            )

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }

        return assignmentId
    }

    fun getCurrentDeliveryAssignment(orderId: Long): DeliveryAssignment? {
        require(orderId > 0L) { "Invalid order ID." }

        return readableDatabase.query(
            "delivery_assignments",
            null,
            "order_id = ? AND status = 'ASSIGNED'",
            arrayOf(orderId.toString()),
            null,
            null,
            "assignment_id DESC",
            "1"
        ).use { cursor ->
            if (cursor.moveToFirst()) {
                readDeliveryAssignment(cursor)
            } else {
                null
            }
        }
    }

    fun getDeliveryAssignmentHistory(orderId: Long): List<DeliveryAssignment> {
        require(orderId > 0L) { "Invalid order ID." }

        return readableDatabase.query(
            "delivery_assignments",
            null,
            "order_id = ?",
            arrayOf(orderId.toString()),
            null,
            null,
            "assignment_id ASC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(readDeliveryAssignment(cursor))
                }
            }
        }
    }

    fun getAssignedOrderIdsForExecutive(executiveId: Long): List<Long> {
        require(executiveId > 0L) { "Invalid executive ID." }

        return readableDatabase.query(
            "delivery_assignments",
            arrayOf("order_id"),
            "executive_id = ? AND status = 'ASSIGNED'",
            arrayOf(executiveId.toString()),
            null,
            null,
            "assigned_at DESC, assignment_id DESC"
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(cursor.getLong(0))
                }
            }
        }
    }

    private fun readDeliveryAssignment(cursor: Cursor): DeliveryAssignment {
        return DeliveryAssignment(
            assignmentId = cursor.getLong(
                cursor.getColumnIndexOrThrow("assignment_id")
            ),
            orderId = cursor.getLong(
                cursor.getColumnIndexOrThrow("order_id")
            ),
            executiveId = cursor.getLong(
                cursor.getColumnIndexOrThrow("executive_id")
            ),
            assignedAt = cursor.getString(
                cursor.getColumnIndexOrThrow("assigned_at")
            ),
            status = DeliveryAssignmentStatus.valueOf(
                cursor.getString(cursor.getColumnIndexOrThrow("status"))
            )
        )
    }

    fun getAssignedOrdersForExecutive(executiveId: Long): List<Order> {
        require(executiveId > 0L) { "Invalid executive ID." }

        val db = readableDatabase
        val result = mutableListOf<Order>()

        db.query(
            "orders",
            null,
            """
            order_id IN (
                SELECT order_id
                FROM delivery_assignments
                WHERE executive_id = ? AND status = 'ASSIGNED'
            )
            AND status NOT IN ('DELIVERED', 'CANCELLED')
            """.trimIndent(),
            arrayOf(executiveId.toString()),
            null,
            null,
            "order_date ASC, order_id ASC"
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
                            cursor.getString(
                                cursor.getColumnIndexOrThrow("status")
                            )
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


    fun getCustomerDailyConsumptionSchedules(
        customerId: Long
    ): List<DailyConsumptionSchedule> {
        require(customerId > 0) { "Invalid customer ID." }

        val schedules = mutableListOf<DailyConsumptionSchedule>()

        readableDatabase.query(
            "customer_daily_consumption",
            null,
            "customer_id = ?",
            arrayOf(customerId.toString()),
            null,
            null,
            "product_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                schedules.add(
                    DailyConsumptionSchedule(
                        customerId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("customer_id")
                        ),
                        productId = cursor.getString(
                            cursor.getColumnIndexOrThrow("product_id")
                        ),
                        dailyQuantity = cursor.getInt(
                            cursor.getColumnIndexOrThrow("daily_quantity")
                        ),
                        selectedDays = cursor.getString(
                            cursor.getColumnIndexOrThrow("selected_days")
                        ).split(",").filter { it.isNotBlank() }.toSet(),
                        isActive = cursor.getInt(
                            cursor.getColumnIndexOrThrow("is_active")
                        ) == 1,
                        updatedAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("updated_at")
                        )
                    )
                )
            }
        }

        return schedules
    }

    fun saveCustomerDailyConsumptionSchedule(
        customerId: Long,
        productId: String,
        dailyQuantity: Int,
        selectedDays: Set<String>,
        updatedAt: String
    ) {
        require(customerId > 0) { "Invalid customer ID." }
        require(productId.isNotBlank()) { "Product is required." }
        require(dailyQuantity > 0) { "Daily quantity must be positive." }
        require(updatedAt.isNotBlank()) { "Update timestamp is required." }

        val dayOrder = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        require(selectedDays.isNotEmpty()) { "Select at least one day." }
        require(selectedDays.all { it in dayOrder }) { "Invalid selected day." }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val availableTokens = db.rawQuery(
                """
                SELECT COALESCE(SUM(
                    CASE
                        WHEN transaction_type = 'CREDIT' THEN tokens
                        WHEN transaction_type = 'DEBIT' THEN -tokens
                        ELSE 0
                    END
                ), 0) AS available_tokens
                FROM wallet_transactions
                WHERE customer_id = ? AND product_id = ?
                """.trimIndent(),
                arrayOf(customerId.toString(), productId)
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getLong(
                        cursor.getColumnIndexOrThrow("available_tokens")
                    )
                } else {
                    0L
                }
            }

            val requiredTokens = dailyQuantity.toLong() * selectedDays.size
            require(availableTokens >= requiredTokens) {
                "Insufficient wallet tokens for this weekly schedule."
            }

            val values = ContentValues().apply {
                put("customer_id", customerId)
                put("product_id", productId)
                put("daily_quantity", dailyQuantity)
                put(
                    "selected_days",
                    dayOrder.filter { it in selectedDays }.joinToString(",")
                )
                put("is_active", 1)
                put("updated_at", updatedAt)
            }

            val exists = db.query(
                "customer_daily_consumption",
                arrayOf("customer_id"),
                "customer_id = ? AND product_id = ?",
                arrayOf(customerId.toString(), productId),
                null,
                null,
                null
            ).use { it.moveToFirst() }

            if (exists) {
                db.update(
                    "customer_daily_consumption",
                    values,
                    "customer_id = ? AND product_id = ?",
                    arrayOf(customerId.toString(), productId)
                )
            } else {
                db.insertOrThrow("customer_daily_consumption", null, values)
            }

            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }


    private fun getAvailableWalletTokens(
        db: SQLiteDatabase,
        customerId: Long,
        productId: String
    ): Long {
        return db.rawQuery(
            """
            SELECT COALESCE(SUM(
                CASE
                    WHEN transaction_type = 'CREDIT' THEN tokens
                    WHEN transaction_type = 'DEBIT' THEN -tokens
                    ELSE 0
                END
            ), 0)
            FROM wallet_transactions
            WHERE customer_id = ? AND product_id = ?
            """.trimIndent(),
            arrayOf(customerId.toString(), productId)
        ).use { cursor ->
            if (cursor.moveToFirst()) cursor.getLong(0) else 0L
        }
    }

    fun submitCustomerConsumptionRequest(
        customerId: Long,
        items: List<ConsumptionRequestItem>,
        createdAt: String
    ): Long {
        require(customerId > 0) { "Invalid customer ID." }
        require(items.isNotEmpty()) { "Add at least one product." }
        require(createdAt.isNotBlank()) { "Request timestamp is required." }

        val dayOrder = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
        require(items.map { it.productId }.distinct().size == items.size) {
            "A product can only appear once in a request."
        }

        items.forEach { item ->
            require(item.productId in PRODUCT_FAMILY_BY_ID) { "Invalid product: ${item.productId}" }
            require(item.dailyQuantity > 0) { "Daily quantity must be positive." }
            require(item.selectedDays.isNotEmpty()) { "Select at least one day." }
            require(item.selectedDays.all { it in dayOrder }) { "Invalid selected day." }
        }

        val db = writableDatabase
        db.beginTransaction()
        try {
            val customerExists = db.query(
                TABLE_CUSTOMERS,
                arrayOf(COLUMN_ID),
                "$COLUMN_ID = ?",
                arrayOf(customerId.toString()),
                null, null, null
            ).use { it.moveToFirst() }
            require(customerExists) { "Subscriber not found." }

            val hasPending = db.query(
                "consumption_requests",
                arrayOf("request_id"),
                "customer_id = ? AND status = 'PENDING'",
                arrayOf(customerId.toString()),
                null, null, null
            ).use { it.moveToFirst() }
            require(!hasPending) { "A consumption request is already pending." }

            items.forEach { item ->
                val available = getAvailableWalletTokens(db, customerId, item.productId)
                val required = item.dailyQuantity.toLong() * item.selectedDays.size
                require(available >= required) {
                    "Insufficient wallet tokens for ${item.productId}."
                }
            }

            val requestValues = ContentValues().apply {
                put("customer_id", customerId)
                put("status", "PENDING")
                put("created_at", createdAt)
                put("updated_at", createdAt)
            }
            val requestId = db.insertOrThrow(
                "consumption_requests", null, requestValues
            )

            items.forEach { item ->
                val itemValues = ContentValues().apply {
                    put("request_id", requestId)
                    put("product_id", item.productId)
                    put("daily_quantity", item.dailyQuantity)
                    put(
                        "selected_days",
                        dayOrder.filter { it in item.selectedDays }.joinToString(",")
                    )
                }
                db.insertOrThrow("consumption_request_items", null, itemValues)
            }

            db.setTransactionSuccessful()
            return requestId
        } finally {
            db.endTransaction()
        }
    }

    private fun readConsumptionRequestItems(
        db: SQLiteDatabase,
        requestId: Long
    ): List<ConsumptionRequestItem> {
        val items = mutableListOf<ConsumptionRequestItem>()
        db.query(
            "consumption_request_items",
            null,
            "request_id = ?",
            arrayOf(requestId.toString()),
            null, null,
            "request_item_id ASC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                items.add(
                    ConsumptionRequestItem(
                        requestItemId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("request_item_id")
                        ),
                        requestId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("request_id")
                        ),
                        productId = cursor.getString(
                            cursor.getColumnIndexOrThrow("product_id")
                        ),
                        dailyQuantity = cursor.getInt(
                            cursor.getColumnIndexOrThrow("daily_quantity")
                        ),
                        selectedDays = cursor.getString(
                            cursor.getColumnIndexOrThrow("selected_days")
                        ).split(",").filter { it.isNotBlank() }.toSet()
                    )
                )
            }
        }
        return items
    }

    private fun readConsumptionRequests(
        selection: String,
        selectionArgs: Array<String>
    ): List<ConsumptionRequest> {
        val requests = mutableListOf<ConsumptionRequest>()
        readableDatabase.query(
            "consumption_requests",
            null,
            selection,
            selectionArgs,
            null, null,
            "created_at DESC, request_id DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                val requestId = cursor.getLong(
                    cursor.getColumnIndexOrThrow("request_id")
                )
                requests.add(
                    ConsumptionRequest(
                        requestId = requestId,
                        customerId = cursor.getLong(
                            cursor.getColumnIndexOrThrow("customer_id")
                        ),
                        status = ConsumptionRequestStatus.valueOf(
                            cursor.getString(cursor.getColumnIndexOrThrow("status"))
                        ),
                        adminNote = cursor.getString(
                            cursor.getColumnIndexOrThrow("admin_note")
                        ),
                        createdAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("created_at")
                        ),
                        updatedAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("updated_at")
                        ),
                        reviewedAt = cursor.getString(
                            cursor.getColumnIndexOrThrow("reviewed_at")
                        ),
                        items = readConsumptionRequestItems(readableDatabase, requestId)
                    )
                )
            }
        }
        return requests
    }

    fun getPendingConsumptionRequests(): List<ConsumptionRequest> {
        return readConsumptionRequests("status = ?", arrayOf("PENDING"))
    }

    fun getCustomerConsumptionRequests(
        customerId: Long
    ): List<ConsumptionRequest> {
        require(customerId > 0) { "Invalid customer ID." }
        return readConsumptionRequests(
            "customer_id = ?",
            arrayOf(customerId.toString())
        )
    }

    fun approveConsumptionRequest(
        requestId: Long,
        reviewedAt: String,
        adminNote: String? = null
    ): Boolean {
        require(requestId > 0) { "Invalid request ID." }
        require(reviewedAt.isNotBlank()) { "Review timestamp is required." }

        val db = writableDatabase
        db.beginTransaction()
        try {
            var customerId = 0L
            val pending = db.query(
                "consumption_requests",
                arrayOf("customer_id"),
                "request_id = ? AND status = 'PENDING'",
                arrayOf(requestId.toString()),
                null, null, null
            ).use { cursor ->
                if (cursor.moveToFirst()) {
                    customerId = cursor.getLong(0)
                    true
                } else false
            }
            if (!pending) return false

            val items = readConsumptionRequestItems(db, requestId)
            require(items.isNotEmpty()) { "Request has no products." }

            items.forEach { item ->
                require(item.productId in PRODUCT_FAMILY_BY_ID) {
                    "Invalid product: ${item.productId}"
                }
                require(item.dailyQuantity > 0 && item.selectedDays.isNotEmpty()) {
                    "Invalid requested schedule."
                }
                require(item.selectedDays.all {
                    it in setOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
                }) {
                    "Request contains an invalid day selection."
                }
                val available = getAvailableWalletTokens(db, customerId, item.productId)
                val required = item.dailyQuantity.toLong() * item.selectedDays.size
                require(available >= required) {
                    "Insufficient wallet tokens for ${item.productId}."
                }
            }

            val deactivateValues = ContentValues().apply {
                put("is_active", 0)
                put("updated_at", reviewedAt)
            }
            db.update(
                "customer_daily_consumption",
                deactivateValues,
                "customer_id = ?",
                arrayOf(customerId.toString())
            )

            val dayOrder = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")
            items.forEach { item ->
                val values = ContentValues().apply {
                    put("customer_id", customerId)
                    put("product_id", item.productId)
                    put("daily_quantity", item.dailyQuantity)
                    put(
                        "selected_days",
                        dayOrder.filter { it in item.selectedDays }.joinToString(",")
                    )
                    put("is_active", 1)
                    put("updated_at", reviewedAt)
                }
                db.insertWithOnConflict(
                    "customer_daily_consumption",
                    null,
                    values,
                    SQLiteDatabase.CONFLICT_REPLACE
                )
            }

            val requestValues = ContentValues().apply {
                put("status", "APPROVED")
                put("updated_at", reviewedAt)
                put("reviewed_at", reviewedAt)
                if (adminNote == null) putNull("admin_note")
                else put("admin_note", adminNote)
            }
            val updated = db.update(
                "consumption_requests",
                requestValues,
                "request_id = ? AND status = 'PENDING'",
                arrayOf(requestId.toString())
            )
            check(updated == 1) { "Request approval could not be finalized." }

            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    fun rejectConsumptionRequest(
        requestId: Long,
        reviewedAt: String,
        adminNote: String? = null
    ): Boolean {
        require(requestId > 0) { "Invalid request ID." }
        require(reviewedAt.isNotBlank()) { "Review timestamp is required." }

        val values = ContentValues().apply {
            put("status", "REJECTED")
            put("updated_at", reviewedAt)
            put("reviewed_at", reviewedAt)
            if (adminNote == null) putNull("admin_note")
            else put("admin_note", adminNote)
        }
        return writableDatabase.update(
            "consumption_requests",
            values,
            "request_id = ? AND status = 'PENDING'",
            arrayOf(requestId.toString())
        ) == 1
    }

    fun pauseCustomerDailyConsumptionSchedule(
        customerId: Long,
        productId: String,
        updatedAt: String
    ) {
        require(customerId > 0) { "Invalid customer ID." }
        require(productId.isNotBlank()) { "Product is required." }
        require(updatedAt.isNotBlank()) { "Update timestamp is required." }

        val values = ContentValues().apply {
            put("is_active", 0)
            put("updated_at", updatedAt)
        }

        writableDatabase.update(
            "customer_daily_consumption",
            values,
            "customer_id = ? AND product_id = ?",
            arrayOf(customerId.toString(), productId)
        )
    }

    companion object {
        private const val DATABASE_NAME = "rk_nandini_customers.db"
        private const val DATABASE_VERSION = 8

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
