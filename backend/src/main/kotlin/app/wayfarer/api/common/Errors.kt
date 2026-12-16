package app.wayfarer.api.common

import org.springframework.http.HttpStatus
import org.springframework.http.ProblemDetail
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

class NotFoundException(message: String) : RuntimeException(message)
class BadRequestException(message: String) : RuntimeException(message)
class UpstreamException(message: String, cause: Throwable? = null) : RuntimeException(message, cause)

@RestControllerAdvice
class ApiExceptionHandler {
    @ExceptionHandler(NotFoundException::class)
    fun notFound(e: NotFoundException) = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, e.message)

    @ExceptionHandler(BadRequestException::class)
    fun badRequest(e: BadRequestException) = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, e.message)

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun invalid(e: MethodArgumentNotValidException) = ProblemDetail.forStatusAndDetail(
        HttpStatus.BAD_REQUEST,
        e.bindingResult.fieldErrors.joinToString { "${it.field}: ${it.defaultMessage}" },
    )

    @ExceptionHandler(UpstreamException::class)
    fun upstream(e: UpstreamException) = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.message)
}
