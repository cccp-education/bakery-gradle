package bakery.pos

import io.cucumber.junit.platform.engine.Constants.FEATURES_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.FILTER_TAGS_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.GLUE_PROPERTY_NAME
import io.cucumber.junit.platform.engine.Constants.PLUGIN_PROPERTY_NAME
import org.junit.platform.suite.api.ConfigurationParameter
import org.junit.platform.suite.api.IncludeEngines
import org.junit.platform.suite.api.Suite

/**
 * GBL-025 — POS BDD proof that does not need the private `office` site tree.
 *
 * Runs the pure POS business features (`@forms`, `@orders`, sales tunnel) and
 * skips `@deployment`, whose assertions are tied to the talaria JBake tree.
 */
@Suite
@IncludeEngines("cucumber")
@ConfigurationParameter(key = GLUE_PROPERTY_NAME, value = "bakery.pos")
@ConfigurationParameter(key = FILTER_TAGS_PROPERTY_NAME, value = "not @deployment")
@ConfigurationParameter(
    key = PLUGIN_PROPERTY_NAME,
    value = "pretty, html:build/reports/cucumber-pos-fixture.html, json:build/reports/cucumber-pos-fixture.json",
)
@ConfigurationParameter(key = FEATURES_PROPERTY_NAME, value = "src/posTest/resources/features")
class PosFixtureCucumberRunner
