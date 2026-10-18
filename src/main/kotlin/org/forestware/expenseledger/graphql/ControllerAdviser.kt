package org.forestware.expenseledger.graphql

import graphql.GraphQLError
import graphql.GraphqlErrorBuilder
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.transaction.NonPositiveAmountException
import org.forestware.expenseledger.domain.transaction.TransactionException
import org.forestware.expenseledger.domain.transaction.UndeletableCategoryException
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler
import org.springframework.graphql.execution.ErrorType
import org.springframework.web.bind.annotation.ControllerAdvice

@ControllerAdvice
class ControllerAdviser {
    @GraphQlExceptionHandler
    fun handle(
        ex: ExpenseLedgerException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        ex.toGraphQLError(builder)

    @GraphQlExceptionHandler
    fun handle(
        ex: CurrencyMismatchException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.CURRENCY_MISMATCH, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: NonPositiveAmountException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.NON_POSITIVE_AMOUNT, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: TransactionException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.INVALID_TRANSACTION, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: UndeletableCategoryException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.CATEGORY_UNDELETABLE, ex)

    private fun badRequest(
        builder: GraphqlErrorBuilder<*>,
        code: ErrorCode,
        ex: RuntimeException,
    ): GraphQLError =
        builder
            .errorType(ErrorType.BAD_REQUEST)
            .message(ex.message)
            .extensions(mapOf("code" to code))
            .build()
}
