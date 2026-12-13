package org.forestware.expenseledger.graphql

import graphql.GraphQLError
import graphql.GraphqlErrorBuilder
import org.forestware.expenseledger.domain.BlankNameException
import org.forestware.expenseledger.domain.CurrencyMismatchException
import org.forestware.expenseledger.domain.SubMinorUnitAmountException
import org.forestware.expenseledger.domain.transaction.DefaultCategoryNotFoundException
import org.forestware.expenseledger.domain.transaction.NonPositiveAmountException
import org.forestware.expenseledger.domain.transaction.ProtectedCategoryException
import org.forestware.expenseledger.domain.transaction.TransactionException
import org.hibernate.exception.ConstraintViolationException
import org.hibernate.exception.ConstraintViolationException.ConstraintKind
import org.springframework.dao.DataIntegrityViolationException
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
        ex: BlankNameException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.BLANK_NAME, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: SubMinorUnitAmountException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.SUB_MINOR_UNIT_AMOUNT, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: TransactionException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.INVALID_TRANSACTION, ex)

    @GraphQlExceptionHandler
    fun handle(
        ex: DefaultCategoryNotFoundException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        builder
            .errorType(ErrorType.INTERNAL_ERROR)
            .message(ex.message)
            .extensions(mapOf("code" to ErrorCode.CATEGORY_DEFAULTS_NOT_FOUND))
            .build()

    @GraphQlExceptionHandler
    fun handle(
        ex: ProtectedCategoryException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        badRequest(builder, ErrorCode.CATEGORY_PROTECTED, ex)

    /**
     * Account and category names are the only unique keys clients set.
     * Other violations stay internal errors.
     */
    @GraphQlExceptionHandler
    fun handle(
        ex: DataIntegrityViolationException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError? {
        val cause = ex.cause as? ConstraintViolationException
        if (cause?.kind != ConstraintKind.UNIQUE) return null
        return builder
            .errorType(ErrorType.BAD_REQUEST)
            .message("Name is already taken")
            .extensions(mapOf("code" to ErrorCode.NAME_TAKEN))
            .build()
    }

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
