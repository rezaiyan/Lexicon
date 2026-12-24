package data.core.network.error

class AuthenticationException(message: String, val statusCode: Int = 401) : Exception(message)

/** [errorCode] is the machine-readable code of a 409, where one status has several meanings. */
class ServerException(message: String, val statusCode: Int = 500, val errorCode: String? = null) : Exception(message)

open class NetworkException(message: String) : Exception(message)
class TimeoutException(message: String) : NetworkException(message)

/** HTTP 429: the user hit the server's call limit; it resets within minutes. */
class RateLimitedException(message: String) : Exception(message)

/** HTTP 402: the feature needs premium. Not an auth error — the session stays valid. */
class PremiumRequiredException(message: String) : Exception(message)

/** HTTP 402 with code INSUFFICIENT_CREDITS: the AI action costs more credits than the user has. */
class InsufficientCreditsException(message: String) : Exception(message)

/** The server would not use the learner's AI instructions; [code] is one of the `INSTRUCTIONS_*` codes. */
class InstructionsRefusedException(val code: String) : Exception("Instructions refused: $code")

