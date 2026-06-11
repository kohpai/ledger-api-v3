package org.forestware.expenseledger.graphql

import graphql.GraphQLError
import org.springframework.graphql.execution.ErrorType

enum class ErrorCode {
    RESOURCE_NOT_FOUND,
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
