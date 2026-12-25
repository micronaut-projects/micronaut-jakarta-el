from typing import Annotated

from jakarta.inject import Inject, Singleton
from micronaut.el.example.eligible import Eligible
from micronaut.test.extensions.junit5.annotation import MicronautTest
from org.junit.jupiter.api import Test

from example.Customer import Customer
from example.NotEligibleException import NotEligibleException


@Singleton
class NameService:

    # as a condition the name is a Boolean, which is only true for "true", and as a message it is a String
    @Eligible(value="${ customer.name }", otherwise="${ customer.name }")
    def check(self, customer: Customer) -> str:
        return customer.name


@MicronautTest
class EligibleReuseTest:

    service: Annotated[NameService, Inject]

    @Test
    def test_the_same_text_is_a_condition_and_a_message(self):
        try:
            self.service.check(Customer("Bob", 15, "CZ"))
        except NotEligibleException as rejected:
            assert str(rejected) == "Bob"
        else:
            assert False, "the check should have been rejected"
