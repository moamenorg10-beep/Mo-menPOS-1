package com.moamen.pos.data.dao

import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.moamen.pos.data.model.CartDraftRow

/** مسودة السلة (صف واحد). جزء من PosDao. */
interface CartDraftDao {
    @Query("SELECT * FROM cart_drafts WHERE id = 1")
    suspend fun getCartDraftRow(): CartDraftRow?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun saveCartDraftRow(row: CartDraftRow)

    @Query("DELETE FROM cart_drafts")
    suspend fun clearCartDraftRow()
}
