@forms
Feature: Contact form plumbing

  As a talaria learner
  I want the contact form to validate my input and deliver it through the shared
  email + store channels
  So that messages reach the support team without any network or secret in Cercle 1

  Background:
    Given a contact service with email and store mocks

  Scenario: Valid message is delivered through both channels
    When I submit a valid contact message
    Then the email channel recorded the message
    And the store channel recorded the message
    And the delivery succeeded

  Scenario: Invalid email is rejected before contacting any channel
    Given the form is filled except email is "not-an-email"
    When I submit the contact message
    Then the submission is rejected with field "email"
    And no channel recorded any message

  Scenario: Honeypot content fakes success and records nothing
    Given the form is filled with honeypot "spam"
    When I submit the contact message
    Then the submission is faked as success
    And no channel recorded any message

  Scenario: Email failure degrades but store keeps the message
    Given the email channel fails
    When I submit a valid contact message
    Then the submission is delivered without email
    And the store channel recorded the message

  Scenario: Store failure degrades but email keeps the message
    Given the store channel fails
    When I submit a valid contact message
    Then the submission is delivered with email
    And the store channel rejected the message

  Scenario: A dial-code formatted phone is accepted and normalised
    Given the form is filled with phone "06 12 34 56 78"
    When I submit the contact message
    Then the submission is delivered
    And the channels recorded the normalised phone "0612345678"

  Scenario: An E164 phone with country grouping is accepted and normalised
    Given the form is filled with phone "+33 6 12 34 56 78"
    When I submit the contact message
    Then the submission is delivered
    And the channels recorded the normalised phone "+33612345678"

  Scenario: A malformed phone is rejected before contacting any channel
    Given the form is filled with phone "abc"
    When I submit the contact message
    Then the submission is rejected with field "phone"
    And no channel recorded any message
