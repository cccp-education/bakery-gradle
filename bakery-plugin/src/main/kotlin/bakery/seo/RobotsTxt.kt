package bakery.seo

/**
 * CHE-BAKERY-EXTRACT US-4 — the `robots.txt` body, submitting one sitemap per
 * deployed language.
 *
 * `robots.txt` has no language directive: language discovery is the sitemap's
 * job. The only i18n responsibility is to **submit every sitemap** — the
 * reference at the root and one per variant under `/{lang}/`. A site that submits
 * only two sitemaps leaves the other languages unsubmitted (the cheroliv.com SEO
 * report S-033).
 *
 * Site-agnostic: the host, the language list and the reference language are
 * caller data (never hardcoded). Pure string builder: no I/O, no Gradle.
 */
public object RobotsTxt {
    public fun render(
        siteHost: String,
        languages: List<String>,
        defaultLanguage: String,
    ): String {
        require(siteHost.endsWith("/")) { "siteHost must end with '/', was '$siteHost'" }
        return buildString {
            append("User-agent: *\n")
            append("Disallow:\n\n")
            ordered(languages, defaultLanguage).forEach { language ->
                val prefix = if (language == defaultLanguage) "" else "$language/"
                append("Sitemap: ${siteHost}${prefix}sitemap.xml\n")
            }
        }
    }

    private fun ordered(
        languages: List<String>,
        defaultLanguage: String,
    ): List<String> = listOf(defaultLanguage) + languages.filter { it != defaultLanguage }
}
