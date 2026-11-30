@article-images
Feature: AI article images

  Scenario: Homepage scope keeps the first three articles
    Given ten articles for image planning
    When I plan images with scope "homepage"
    Then the image plan has 3 articles

  Scenario: Prompt is deterministic and grounded
    Given an image article titled "Kotlin DSL" tagged "kotlin, gradle"
    When I build the image prompt with style "flat"
    Then the image prompt contains the title and the style

  Scenario: Cache key changes with the seed
    When I compute an image cache key with seed 1
    And I compute an image cache key with seed 2
    Then the image cache keys differ

  Scenario: Generator falls back to the next provider
    Given a failing image provider and a succeeding image provider
    When I generate an image
    Then the image comes from the succeeding provider
