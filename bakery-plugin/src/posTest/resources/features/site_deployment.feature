@deployment
Feature: Site deployment contract

  As the talaria operator
  I want the baked site to produce the expected pages and assets
  So that the deployment contract is guaranteed before publishing

  Scenario: Bake produces the core pages
    Given the talaria JBake source exists
    When I bake the site
    Then the output contains the page "index.html"
    And the output contains the page "catalogue.html"
    And the output contains the page "details.html"
    And the output contains the page "panier.html"
    And the output contains the page "suivi.html"
    And the output contains the page "confirmation.html"
    And the output contains the page "about.html"
    And the output contains the page "contact.html"
    And the output contains the page "support.html"

  Scenario: Bake preserves the site assets
    Given the talaria JBake source exists
    When I bake the site
    Then the output contains the asset "css/style.css"
    And the output contains the asset "js/header.js"
    And the output contains the asset "js/i18n.js"
    And the output contains the asset "js/contact.js"

  Scenario: Baked support page contains the contact form
    Given the talaria JBake source exists
    When I bake the site
    Then the baked "support.html" references 'id="contact-form"'
    And the baked "support.html" references 'name="hp_name"'
    And the baked "support.html" references 'name="email"'
    And the baked "support.html" references "js/contact.js"

  Scenario: Baked index references the stylesheet
    Given the talaria JBake source exists
    When I bake the site
    Then the baked "index.html" references "css/style.css"

  Scenario: Baked pages are rendered from Thymeleaf, not FreeMarker
    Given the talaria JBake source exists
    When I bake the site
    Then the baked "index.html" does not contain '<#include'
    And the baked "index.html" references 'id="site-header"'
    And the baked "index.html" references 'id="site-footer"'
    And the baked "index.html" references "js/header.js"
    And the baked "support.html" does not contain '<#include'
    And the baked "support.html" references 'id="site-header"'

  Scenario: The favicon derived from the winged sandal ships on source and bake
    Given the talaria JBake source exists
    When I bake the site
    Then the output contains the asset "img/favicon.svg"
    And the output contains the asset "img/favicon-32.png"
    And the baked "index.html" references '<link rel="icon" type="image/svg+xml"'
    And the baked "index.html" references "img/favicon.svg"
    And the deployment favicon contract is satisfied

  Scenario: Deployment contract verifies the full site
    Given the talaria JBake source exists
    When I bake the site
    Then the deployment contract is satisfied

  Scenario: No navigable page exposes a dead internal link
    Given the talaria JBake source exists
    When I bake the site
    Then no baked page has a dead internal link

  Scenario: No baked page exposes a raw i18n key
    Given the talaria JBake source exists
    When I bake the site
    Then no baked page exposes a raw i18n key

  Scenario: Template sources follow the workspace thyme convention
    Given the talaria JBake source exists
    When I bake the site
    Then no template source is kept outside the thyme convention

  Scenario: Phone field carries the international dial-code selector
    Given the talaria JBake source exists
    When I bake the site
    Then the phone field carries the international dial-code selector

  Scenario: The site sells training without claiming to be a Qualiopi organism
    Given the talaria JBake source exists
    When I bake the site
    Then no source claims a regulated training organism status

  Scenario: The vitrine pages carry their editorial substance
    Given the talaria JBake source exists
    When I bake the site
    Then every vitrine page carries its editorial sections

  Scenario: The article and editorial templates are localized
    Given the talaria JBake source exists
    When I bake the site
    Then the article and editorial templates are localized

  Scenario: The baked pages meet the accessibility baseline
    Given the talaria JBake source exists
    When I bake the site
    Then the baked pages meet the accessibility baseline

  Scenario: The Firebase bootstrap is wired without committing a project identity
    Given the talaria JBake source exists
    When I bake the site
    Then the Firebase plumbing is wired and carries no committed project identity

  Scenario: The maquette stays at the cutting edge of the migrated site
    Given the talaria JBake source exists
    When I bake the site
    Then the maquette mirrors the migrated site

  Scenario: The maquette is the development source of the site JavaScript
    Given the talaria JBake source exists
    When I bake the site
    Then the maquette ships every site module and wires the Firebase bootstrap

  Scenario: The Firestore order store implements the TALARIA.DB order surface
    Given the talaria JBake source exists
    When I bake the site
    Then the Firebase order store implements the TALARIA.DB order surface

  Scenario: The Firebase checkout gateway sends the order to the checkout callable
    Given the talaria JBake source exists
    When I bake the site
    Then the Firebase payment gateway sends the order to the checkout callable

  Scenario: The maquette carries the promoted design system
    Given the talaria JBake source exists
    When I bake the site
    Then the maquette carries the promoted design system

  Scenario: The site adopts the design system the maquette promotes
    Given the talaria JBake source exists
    When I bake the site
    Then the site adopts the design system the maquette promotes

  Scenario: Every supported language covers the full reference translation floor
    Given the talaria JBake source exists
    When I bake the site
    Then every supported language covers the full reference translation floor

  Scenario: The catalogue page carries the promoted catalogue design system
    Given the talaria JBake source exists
    When I bake the site
    Then the catalogue page carries the promoted catalogue design system

  Scenario: Every supported language ships the localised catalogue
    Given the talaria JBake source exists
    When I bake the site
    Then every supported language ships the localised catalogue

  Scenario: The support page carries the promoted support design system
    Given the talaria JBake source exists
    When I bake the site
    Then the support page carries the promoted support design system

  Scenario: The transaction tunnel pages carry the promoted tunnel design system
    Given the talaria JBake source exists
    When I bake the site
    Then the transaction tunnel pages carry the promoted tunnel design system

  Scenario: Every page ships a usable mobile navigation disclosure
    Given the talaria JBake source exists
    When I bake the site
    Then every baked page ships a usable mobile navigation disclosure

  Scenario: The responsive breakpoint scale is documented and the nav is never hidden without its toggle
    Given the talaria JBake source exists
    When I bake the site
    Then the responsive contract holds on the maquette and the baked site

  Scenario: The stylesheet uses only the documented breakpoints and no track overflows a 320px viewport
    Given the talaria JBake source exists
    When I bake the site
    Then the breakpoint scale is free of orphan values and every grid fits a 320px viewport

  Scenario: Small screens stack the hero panel and audience visual instead of hiding them
    Given the talaria JBake source exists
    When I bake the site
    Then the content panels are stacked, never hidden, on small screens

  Scenario: The audience pills share one left edge at every width and the step columns align on the stacked column
    Given the talaria JBake source exists
    When I bake the site
    Then the audience pills and the steps share one vertical axis on the stacked column

  Scenario: The baked site carries the responsive foundations end to end
    Given the talaria JBake source exists
    When I bake the site
    Then every baked page carries the responsive viewport and mounts the mobile disclosure

  Scenario: The mobile header fits a 320px viewport without clipping its language menu
    Given the talaria JBake source exists
    When I bake the site
    Then the baked header fits a 320px viewport without clipping its language menu

  Scenario: The editorial pages carry the shared design system
    Given the talaria JBake source exists
    When I bake the site
    Then the editorial pages carry the shared design system

  Scenario: Every contact form copy shows its success toast
    Given the talaria JBake source exists
    When I bake the site
    Then the contact forms carry the hardened plumbing with a visible success toast

  Scenario: The contact form is armed with the Turnstile anti-bot gate
    Given the talaria JBake source exists
    When I bake the site
    Then the contact form is armed with the Turnstile anti-bot gate without a committed key

  Scenario: The Firestore backend governs the collections the site writes
    Given the talaria JBake source exists
    When I bake the site
    Then the Firestore contract governs the orders and contact_messages collections

  Scenario: The language switch preserves the current page through the shared module
    Given the talaria JBake source exists
    When I bake the site
    Then the same-page language switch is delegated to the shared module without forking

  Scenario: The publication target keeps the canonical domain and stays exclusive
    Given the talaria JBake source exists
    When I bake the site
    Then the publication target is exclusive and carries the canonical domain

  Scenario: The checkout Cloud Function is the server-side price authority
    Given the talaria JBake source exists
    When I bake the site
    Then the checkout Cloud Function prices the order server-side and persists it

  Scenario: The suivi Cloud Function tracks orders by id or contact without a public listing
    Given the talaria JBake source exists
    When I bake the site
    Then the suivi Cloud Function looks orders up by id or contact and reads the orders collection

  Scenario: The onContactMessage Cloud Function notifies the site by email
    Given the talaria JBake source exists
    When I bake the site
    Then the contact Cloud Function watches contact_messages and sends the notification by email

  Scenario: The order backend swaps db.js to Firestore without breaking the local fallback
    Given the talaria JBake source exists
    When I bake the site
    Then the order backend swaps to Firestore once bootstrapped and stays local otherwise

  Scenario: The baked header stays pinned at the top of every page
    Given the talaria JBake source exists
    When I bake the site
    Then the baked header is pinned and every page mounts it

  Scenario: The baked brand hands the site name back to the nav on scroll
    Given the talaria JBake source exists
    When I bake the site
    Then the baked brand hands the site name back to the nav on scroll

  Scenario: The order adapter obeys the hardened Firestore rules
    Given the talaria JBake source exists
    When I bake the site
    Then the order adapter reads orders by id and never lists nor writes them

  Scenario: The maquette mirrors every published image the site serves
    Given the talaria JBake source exists
    When I bake the site
    Then the maquette mirrors every published image the site serves

  Scenario: The bake never publishes the brand derivation workshop
    Given the talaria JBake source exists
    When I bake the site
    Then the bake excludes the raw brand sources and the obsolete tool

  Scenario: The brand book documents an identity that matches the product
    Given the talaria JBake source exists
    When I bake the site
    Then the brand book describes the identity the product ships

  Scenario: The validate workflow is explicit-only and runs the full suite
    Given the talaria JBake source exists
    Then the validate workflow is manual-only, has no push trigger and runs the full check

  Scenario: The deploy workflow smokes the live domain after publishing
    Given the talaria JBake source exists
    Then the deploy workflow smokes the live domain and fails when it serves a foreign site
