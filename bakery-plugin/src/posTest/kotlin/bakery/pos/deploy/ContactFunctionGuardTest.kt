package bakery.pos.deploy

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.io.File

class ContactFunctionGuardTest {
    @Test
    @Tag("site")
    fun `verify passes on the real talaria contact function`() {
        val projectDir = File(System.getProperty("site.projectDir", ".")).absoluteFile

        val result = ContactFunctionGuard().verify(projectDir)

        assertThat(result.isSuccess)
            .withFailMessage("Contact function violations: ${result.violations}")
            .isTrue
    }

    @Test
    fun `verify reports a missing notification builder module`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.BUILDER_MODULE).delete()

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.MISSING_BUILDER_MODULE)
    }

    @Test
    fun `verify reports a missing function entry point`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.ENTRY_POINT).delete()

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.MISSING_ENTRY_POINT)
    }

    @Test
    fun `verify reports a builder module without the notification surface`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.BUILDER_MODULE)
            .writeText(builder().replace("buildNotification", "unrelated"))

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.BUILDER_SURFACE_INCOMPLETE)
    }

    @Test
    fun `verify reports an entry point that does not register the onContactMessage trigger`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("'onContactMessage'", "'unrelated'").replace("onContactMessage", "unrelated"))

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.TRIGGER_NOT_REGISTERED)
    }

    @Test
    fun `verify reports an entry point that does not watch the contact messages document`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("contact_messages/{docId}", "unrelated/{docId}"))

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.DOCUMENT_NOT_WATCHED)
    }

    @Test
    fun `verify reports an entry point that does not ship an email transport`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint().replace("nodemailer", "unrelated"))

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.MAIL_TRANSPORT_MISSING)
    }

    @Test
    fun `verify reports a package manifest without the mail dependency`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.PACKAGE_JSON)
            .writeText("""{ "name": "talaria-functions", "main": "index.js" }""")

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.MISSING_MAIL_DEPENDENCY)
    }

    @Test
    fun `verify reports a committed service account secret`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.BUILDER_MODULE)
            .writeText(builder() + "\n// \"private_key\": \"-----BEGIN PRIVATE KEY-----\"\n")

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.LEAKED_SECRET)
    }

    @Test
    fun `verify reports a leaked mail password`() {
        val project = baseProject()
        File(project, ContactFunctionGuard.ENTRY_POINT)
            .writeText(entryPoint() + "\n// const GMAIL_APP_PASSWORD = 'abcd efgh ijkl mnop';\n")

        val result = ContactFunctionGuard().verify(project)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.LEAKED_SECRET)
    }

    @Test
    fun `verify reports the missing project directory`() {
        val missing = File(System.getProperty("java.io.tmpdir"), "talaria-no-contact-${System.nanoTime()}")

        val result = ContactFunctionGuard().verify(missing)

        assertThat(result.isSuccess).isFalse
        assertThat(result.violations.map { it.kind })
            .contains(ContactFunctionGuard.MISSING_PROJECT_DIRECTORY)
    }

    @Test
    fun `the builder module exposes the primitives the entry point consumes`() {
        assertThat(ContactFunctionGuard.BUILDER_SURFACE).contains(
            "buildNotification",
            "ANONYMOUS",
        )
    }

    // --- fixtures ---------------------------------------------------------

    private fun baseProject(): File {
        val dir = File(System.getProperty("java.io.tmpdir"), "talaria-contact-test-${System.nanoTime()}")
        File(dir, ContactFunctionGuard.BUILDER_MODULE).also { it.parentFile.mkdirs() }.writeText(builder())
        File(dir, ContactFunctionGuard.ENTRY_POINT).writeText(entryPoint())
        File(dir, ContactFunctionGuard.PACKAGE_JSON).writeText(packageManifest())
        return dir
    }

    private fun builder(): String =
        """
        const ANONYMOUS = 'Anonyme';
        function buildNotification(data, options) { return { subject: ANONYMOUS }; }
        module.exports = { buildNotification, ANONYMOUS };
        """.trimIndent()

    private fun entryPoint(): String =
        """
        const { onDocumentCreated } = require('firebase-functions/v2/firestore');
        const nodemailer = require('nodemailer');
        const { buildNotification } = require('./lib/contact');
        const CONTACT_TRIGGER = 'onContactMessage';
        exports[CONTACT_TRIGGER] = onDocumentCreated('contact_messages/{docId}', async (event) => {
          const notification = buildNotification(event.data.data(), { site: 'talaria.school' });
          await nodemailer.createTransport({}).sendMail(notification);
        });
        """.trimIndent()

    private fun packageManifest(): String = """{ "name": "talaria-functions", "main": "index.js", "dependencies": { "nodemailer": "^6.9.16" } }"""
}
