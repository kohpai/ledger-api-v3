package org.forestware.expenseledger.graphql

import org.forestware.expenseledger.domain.Money
import org.forestware.expenseledger.MoneyInput
import org.forestware.expenseledger.domain.transaction.Transfer
import org.springframework.graphql.data.method.annotation.Argument
import org.springframework.graphql.data.method.annotation.MutationMapping
import org.springframework.stereotype.Controller
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal

@Controller
class TransferController(
    private val transferRepository: TransferRepository,
    private val accountRepository: AccountRepository,
) {
    @MutationMapping
    @Transactional
    fun transfer(
        @Argument fromAccountId: Long,
        @Argument toAccountID: Long,
        @Argument amount: MoneyInput,
        @Argument convertedAmount: MoneyInput?,
    ): Transfer {
        val from = accountRepository.findById(fromAccountId).orElseThrow()
        val to = accountRepository.findById(toAccountID).orElseThrow()
        val (amount, currency) = amount
        val converted = convertedAmount?.let { (a, c) -> Money(BigDecimal(a), c) }
        val transfer =
            Transfer(Money(BigDecimal(amount), currency), from, to, converted)
        transfer.commit()
        accountRepository.save(from)
        accountRepository.save(to)
        return transferRepository.save(transfer)
    }
}
