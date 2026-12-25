package example

import io.micronaut.context.ApplicationContext
import io.micronaut.el.example.eligible.Eligible
import jakarta.inject.Singleton
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class EligibleReuseTest {

    @Test
    fun theSameTextIsAConditionAndAMessage() {
        ApplicationContext.run().use { context ->
            val service = context.getBean(NameService::class.java)

            val rejected = assertThrows(NotEligibleException::class.java) {
                service.check(Customer("Bob", 15, "CZ"))
            }
            assertEquals("Bob", rejected.message)
        }
    }
}

@Singleton
open class NameService {

    // as a condition the name is a Boolean, which is only true for "true", and as a message it is a String
    @Eligible(value = "\${ customer.name }", otherwise = "\${ customer.name }")
    open fun check(customer: Customer): String = customer.name
}
