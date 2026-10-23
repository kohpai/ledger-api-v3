package org.forestware.expenseledger.graphql

import graphql.GraphQLError
import org.springframework.graphql.execution.ErrorType

enum class ErrorCode {
    RESOURCE_NOT_FOUND,
    TRANSACTION_FILTER_INVALID_DATE_RANGE,
    TOO_MANY_ROWS,
    TOO_FEW_ROWS,
    CATEGORY_DEFAULTS_NOT_FOUND,
    CURRENCY_MISMATCH,
    NON_POSITIVE_AMOUNT,
    INVALID_TRANSACTION,
    INVALID_DATE_TIME,
    CATEGORY_PROTECTED,
    NAME_TAKEN,
    SUB_MINOR_UNIT_AMOUNT,
    BLANK_NAME,
}

abstract class ExpenseLedgerException(
    val type: ErrorType,
    val code: ErrorCode,
    override val message: String,
) : RuntimeException(message) {
    fun toGraphQLError(builder: GraphQLError.Builder<*>): GraphQLError =
        builder
            .errorType(type)
            .message(message)
            .extensions(mapOf("code" to code))
            .build()
}

class ResourceNotFoundException(message: String) :
    ExpenseLedgerException(
        ErrorType.NOT_FOUND,
        ErrorCode.RESOURCE_NOT_FOUND,
        message,
    )

class TransactionFilterInvalidDateRangeException(message: String) :
    ExpenseLedgerException(
        ErrorType.BAD_REQUEST,
        ErrorCode.TRANSACTION_FILTER_INVALID_DATE_RANGE,
        message,
    )

class TooManyRowsException(message: String) :
    ExpenseLedgerException(
        ErrorType.BAD_REQUEST,
        ErrorCode.TOO_MANY_ROWS,
        message,
    )

class TooFewRowsException(message: String) :
    ExpenseLedgerException(
        ErrorType.BAD_REQUEST,
        ErrorCode.TOO_FEW_ROWS,
        message,
    )

class DefaultCategoryNotFoundException(message: String) :
    ExpenseLedgerException(
        ErrorType.INTERNAL_ERROR,
        ErrorCode.CATEGORY_DEFAULTS_NOT_FOUND,
        message,
    )

class InvalidDateTimeException(message: String) :
    ExpenseLedgerException(
        ErrorType.BAD_REQUEST,
        ErrorCode.INVALID_DATE_TIME,
        message,
    )
