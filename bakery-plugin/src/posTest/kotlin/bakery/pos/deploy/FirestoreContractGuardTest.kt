package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class FirestoreContractGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria Firestore contract`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = FirestoreContractGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Firestore contract violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports the missing firebase configuration`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.FIREBASE_JSON).delete()

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_FIREBASE_CONFIG)
    }

    @Test
    fun `verify reports the missing security rules`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE).delete()

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_RULES)
    }

    @Test
    fun `verify reports the missing indexes declaration`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.INDEXES_FILE).delete()

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_INDEXES)
    }

    @Test
    fun `verify reports a firebase configuration that does not reference the rules`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.FIREBASE_JSON).writeText(
            """{ "firestore": { "indexes": "firestore.indexes.json" } }""",
        )

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_FIRESTORE_REFERENCE)
    }

    @Test
    fun `verify reports a malformed indexes declaration`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.INDEXES_FILE).writeText("{ not json")

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.INVALID_JSON)
    }

    @Test
    fun `verify reports a rule set that forgot a collection`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace(rulesBlock(FirestoreContractGuard.CONTACT_MESSAGES), ""))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations)
            .contains(
                FirestoreViolation(
                    FirestoreContractGuard.MISSING_COLLECTION_RULE,
                    "${FirestoreContractGuard.RULES_FILE} → ${FirestoreContractGuard.CONTACT_MESSAGES}",
                ),
            )
    }

    @Test
    fun `verify reports orders a client could write directly`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow write: if false;", "allow write: if true;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.ORDERS_WRITE_NOT_DENIED)
    }

    @Test
    fun `verify reports orders a client could list by a bare read rule`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow get: if true;", "allow read: if true;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.ORDERS_LIST_NOT_DENIED)
    }

    @Test
    fun `verify reports orders a client could list explicitly`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow list: if false;", "allow list: if true;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.ORDERS_LIST_NOT_DENIED)
    }

    @Test
    fun `verify reports orders whose single document read was removed`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow get: if true;", "allow get: if false;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.ORDERS_GET_NOT_ALLOWED)
    }

    @Test
    fun `verify reports contact messages a client could not create`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow create: if isValidMessage();", "allow create: if false;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.CONTACT_MESSAGES_CREATE_NOT_PUBLIC)
    }

    @Test
    fun `verify reports a create rule that validates nothing`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules().replace("allow create: if isValidMessage();", "allow create: if true;"))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_MESSAGE_VALIDATION)
    }

    @Test
    fun `verify reports the missing status and createdAt composite index`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.INDEXES_FILE)
            .writeText(indexes().replace("\"status\"", "\"unrelated\""))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_COMPOSITE_INDEX)
    }

    @Test
    fun `verify reports the missing contact search index`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.INDEXES_FILE)
            .writeText(indexes().replace("\"contact.email\"", "\"unrelated\""))

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_CONTACT_INDEX)
    }

    @Test
    fun `verify reports a committed service account secret`() {
        val project = baseProject()
        File(project, FirestoreContractGuard.RULES_FILE)
            .writeText(rules() + "\n// \"private_key\": \"-----BEGIN PRIVATE KEY-----\"\n")

        val result = FirestoreContractGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.LEAKED_SECRET)
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-firestore-${System.nanoTime()}")

        val result = FirestoreContractGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(FirestoreContractGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `declaredCollections reads the collections the rules govern`() {
        val declared = FirestoreContractGuard.declaredCollections(rules())

        assertThat(declared).containsExactlyInAnyOrder(
            FirestoreContractGuard.ORDERS,
            FirestoreContractGuard.CONTACT_MESSAGES,
        )
    }

    @Test
    fun `clientCollections reads the collections the client modules talk to`() {
        val orderStore =
            """
            const ORDERS_COLLECTION = 'orders';
            firestore.collection(db, ORDERS_COLLECTION);
            """.trimIndent()
        val contact =
            """
            fb.collection(fb.db, 'contact_messages');
            """.trimIndent()

        assertThat(FirestoreContractGuard.clientCollections(orderStore))
            .containsExactly(FirestoreContractGuard.ORDERS)
        assertThat(FirestoreContractGuard.clientCollections(contact))
            .containsExactly(FirestoreContractGuard.CONTACT_MESSAGES)
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-firestore-test-${System.nanoTime()}")

        File(dir, FirestoreContractGuard.FIREBASE_JSON).also { it.parentFile.mkdirs() }.writeText(firebaseJson())
        File(dir, FirestoreContractGuard.RULES_FILE).writeText(rules())
        File(dir, FirestoreContractGuard.INDEXES_FILE).writeText(indexes())

        return dir
    }

    private fun rulesBlock(collection: String): String = FirestoreContractGuard.ruleBlock(rules(), collection).orEmpty()

    private fun firebaseJson(): String =
        """
        {
          "firestore": {
            "rules": "firestore.rules",
            "indexes": "firestore.indexes.json"
          },
          "emulators": {
            "firestore": { "port": 8080 },
            "ui": { "enabled": true, "port": 4000 }
          }
        }
        """.trimIndent()

    private fun rules(): String =
        """
        rules_version = '2';
        service cloud.firestore {
          match /databases/{database}/documents {
            function isValidMessage() {
              return request.resource.data.keys().hasAll(['name', 'email', 'message']);
            }

            match /orders/{orderId} {
              allow get: if true;
              allow list: if false;
              allow write: if false;
            }

            match /contact_messages/{messageId} {
              allow create: if isValidMessage();
              allow read, update, delete: if false;
            }
          }
        }
        """.trimIndent()

    private fun indexes(): String =
        """
        {
          "indexes": [
            {
              "collectionGroup": "orders",
              "queryScope": "COLLECTION",
              "fields": [
                { "fieldPath": "status", "order": "ASCENDING" },
                { "fieldPath": "createdAt", "order": "DESCENDING" }
              ]
            },
            {
              "collectionGroup": "orders",
              "queryScope": "COLLECTION",
              "fields": [ { "fieldPath": "contact.email", "order": "ASCENDING" } ]
            },
            {
              "collectionGroup": "orders",
              "queryScope": "COLLECTION",
              "fields": [ { "fieldPath": "contact.phone", "order": "ASCENDING" } ]
            }
          ],
          "fieldOverrides": []
        }
        """.trimIndent()
}
