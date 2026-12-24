package com.moamen.pos

import com.moamen.pos.ui.viewmodel.PosViewModel

/** هوية سطر المنتج في السلة (للاختبارات اللي فيها سطر واحد للمنتج). */
internal fun PosViewModel.lineId(productId: Long): String =
    cart.value
        .single { it.product.id == productId }
        .lineId
