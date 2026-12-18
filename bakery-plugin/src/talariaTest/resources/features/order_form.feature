@orders
Feature: Order form plumbing

  As a talaria learner
  I want the checkout form to validate my contact and record my order
  So that the sales tunnel reuses the same verified plumbing as the contact form
  before T-SALES wires the ui2 checkout

  Background:
    Given an order service with email and order store mocks

  Scenario: Valid order identified by email is delivered through both channels
    When I submit a valid order identified by email
    Then the order email channel recorded the order
    And the order store channel recorded the order
    And the order submission delivered successfully

  Scenario: Order identified by phone only is accepted for sale tracking
    Given the order is filled with phone only "0612345678"
    When I submit the order
    Then the order store channel recorded the order
    And the order submission delivered successfully

  Scenario: Order without any contact is rejected before contacting any channel
    Given the order is filled without email and without phone
    When I submit the order
    Then the order submission is rejected with fields "email" and "phone"
    And no order channel recorded any order

  Scenario: Honeypot order fakes success and records nothing
    Given the order is filled with honeypot "spam"
    When I submit the order
    Then the order submission is faked as success
    And no order channel recorded any order

  Scenario: Order email failure degrades but the order store keeps the order
    Given the order email channel fails
    When I submit a valid order identified by email
    Then the order submission is delivered without email
    And the order store channel recorded the order

  Scenario: Order store failure degrades but the order email keeps the order
    Given the order store channel fails
    When I submit a valid order identified by email
    Then the order submission is delivered with email
    And the order store channel rejected the order