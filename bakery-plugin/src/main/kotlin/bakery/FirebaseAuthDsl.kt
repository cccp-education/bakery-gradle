package bakery

/**
 * DSL configuration for Firebase Auth + Comments — BKY-JB-4.
 *
 * Usage:
 * ```
 * bakery {
 *     firebaseAuth {
 *         apiKey = "AIzaSy..."
 *         authDomain = "my-app.firebaseapp.com"
 *         projectId = "my-app"
 *     }
 *     comments {
 *         enabled = true
 *         collection = "comments"
 *     }
 * }
 * ```
 */
public open class FirebaseAuthDsl(
    public var apiKey: String = "",
    public var authDomain: String = "",
    public var projectId: String = "",
)

public open class CommentsDsl(
    public var enabled: Boolean = false,
    public var collection: String = "comments",
)
