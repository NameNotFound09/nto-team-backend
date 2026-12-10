package ru.nto.team
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.*
class ApiException(val status: Int, message: String) : RuntimeException(message)
class FieldErrors(val errors: Map<String, String>) : RuntimeException()
@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(ApiException::class)
    fun domain(error: ApiException): ResponseEntity<Any> =
        ResponseEntity.status(error.status).body(mapOf("error" to error.message))
    @ExceptionHandler(FieldErrors::class)
    fun validation(error: FieldErrors): ResponseEntity<Any> =
        ResponseEntity.badRequest().body(mapOf("errors" to error.errors))
}
