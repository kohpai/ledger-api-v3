package org.forestware.expenseledger.graphql

import graphql.GraphQLError
import graphql.GraphqlErrorBuilder
import org.springframework.graphql.data.method.annotation.GraphQlExceptionHandler
import org.springframework.web.bind.annotation.ControllerAdvice

@ControllerAdvice
class ControllerAdviser {
    @GraphQlExceptionHandler
    fun handle(
        ex: ExpenseLedgerException,
        builder: GraphqlErrorBuilder<*>,
    ): GraphQLError =
        ex.toGraphQLError(builder)
}
