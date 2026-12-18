Feature: Sales tunnel formation
  As a customer
  I want to be able to purchase a training
  So that I receive an order confirmation and can track my order

  Background:
    Given a mocked payment service
    And a mocked order store
    And an order checkout service

  Scenario: Purchase a single training by email
    When I place an order for 1 FPA module with email "client@example.com"
    Then the payment is processed successfully
    And the order is recorded with status "PAYE"
    And I can retrieve the order by its identifier

  Scenario: Purchase a single training by phone only
    When I place an order for 1 CDA module with phone "0123456789"
    Then the payment is processed successfully
    And the order is recorded with status "PAYE"
    And I can retrieve the order by its identifier

  Scenario: Purchase the complete bundle by email and phone
    When I place an order for the FPA bundle with email "client@example.com" and phone "0123456789"
    Then the payment is processed successfully
    And the order is recorded with status "PAYE"
    And I can retrieve the order by its identifier

  Scenario: Purchase multiple modules
    When I place an order for 2 FPA modules and 1 CDA module with email "client@example.com"
    Then the payment is processed successfully
    And the order is recorded with status "PAYE"
    And I can retrieve the order by its identifier

  Scenario: Order without contact is rejected
    When I place an order for 1 FPA module without email nor phone
    Then the payment is not processed
    And the order is not recorded
    And an error is returned indicating that contact is required