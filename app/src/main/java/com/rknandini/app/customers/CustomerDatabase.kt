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
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        throw IllegalStateException(
            "Customer database migration is required: $oldVersion -> $newVersion"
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
        private const val DATABASE_VERSION = 1

        private const val TABLE_CUSTOMERS = "customers"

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
