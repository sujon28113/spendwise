package com.example.domain

import com.example.data.local.DebtEntity
import com.example.data.local.DebtPaymentEntity

object DebtCalculator {
    fun paidAmount(debt: DebtEntity, payments: List<DebtPaymentEntity>): Double =
        payments.filter { it.debtId == debt.id }.sumOf { it.amount }

    fun remainingAmount(debt: DebtEntity, payments: List<DebtPaymentEntity>): Double =
        (debt.amount - paidAmount(debt, payments)).coerceAtLeast(0.0)

    fun requirePaymentWithinRemaining(
        debt: DebtEntity,
        payments: List<DebtPaymentEntity>,
        amount: Double,
        excludingPaymentId: Long? = null
    ) {
        require(amount > 0.0) { "Payment must be greater than zero." }
        val paid = payments.filter {
            it.debtId == debt.id && it.id != excludingPaymentId
        }.sumOf { it.amount }
        require(amount <= debt.amount - paid) { "Payment cannot exceed the remaining amount." }
    }
}
