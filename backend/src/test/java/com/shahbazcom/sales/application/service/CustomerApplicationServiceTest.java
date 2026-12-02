package com.shahbazcom.sales.application.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

import com.shahbazcom.sales.application.exception.ResourceNotFoundException;
import com.shahbazcom.sales.domain.model.Customer;
import com.shahbazcom.sales.domain.model.User;
import com.shahbazcom.sales.domain.model.enums.CustomerStatus;
import com.shahbazcom.sales.domain.repository.CustomerLedgerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepository;
import com.shahbazcom.sales.domain.repository.CustomerRepositoryCustom;
import com.shahbazcom.sales.domain.repository.UserRepository;
import com.shahbazcom.sales.domain.service.CustomerCodeGenerator;
import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class CustomerApplicationServiceTest {

    @Mock private CustomerRepository customerRepository;
    @Mock private CustomerRepositoryCustom customerSearchRepository;
    @Mock private UserRepository userRepository;
    @Mock private CustomerCodeGenerator customerCodeGenerator;
    @Mock private CustomerLedgerRepository customerLedgerRepository;

    private CustomerApplicationService service;

    @BeforeEach
    void setUp() {
        service = new CustomerApplicationService(
                customerRepository, customerSearchRepository, userRepository, customerCodeGenerator, customerLedgerRepository);
    }

    @Test
    void createGeneratesACodeAndSeedsOutstandingBalanceFromOpeningBalance() {
        when(customerCodeGenerator.nextCustomerCode()).thenReturn("CUST-000001");
        when(customerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Customer result = service.create(new CreateCustomerCommand(
                "Acme Trading", "Jane", "+1", "+1", "jane@acme.test", "TAX-1",
                new BigDecimal("500.00"), new BigDecimal("1000.00"), 30, null));

        assertThat(result.getCustomerCode()).isEqualTo("CUST-000001");
        assertThat(result.getOutstandingBalance()).isEqualByComparingTo("500.00");
        assertThat(result.getOpeningBalance()).isEqualByComparingTo("500.00");
        assertThat(result.getStatus()).isEqualTo(CustomerStatus.ACTIVE);
    }

    @Test
    void createDefaultsNullBalancesToZero() {
        when(customerCodeGenerator.nextCustomerCode()).thenReturn("CUST-000002");
        when(customerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Customer result = service.create(
                new CreateCustomerCommand("Acme Trading", null, null, null, null, null, null, null, 0, null));

        assertThat(result.getOpeningBalance()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(result.getCreditLimit()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void createThrowsWhenTheAssignedSalesmanDoesNotExist() {
        UUID salesmanId = UUID.randomUUID();
        when(customerCodeGenerator.nextCustomerCode()).thenReturn("CUST-000003");
        when(userRepository.findById(salesmanId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.create(new CreateCustomerCommand(
                        "Acme", null, null, null, null, null, null, null, 0, salesmanId)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void createAssignsTheSalesmanWhenFound() {
        UUID salesmanId = UUID.randomUUID();
        User salesman = new User();
        when(customerCodeGenerator.nextCustomerCode()).thenReturn("CUST-000004");
        when(userRepository.findById(salesmanId)).thenReturn(Optional.of(salesman));
        when(customerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Customer result = service.create(new CreateCustomerCommand(
                "Acme", null, null, null, null, null, null, null, 0, salesmanId));

        assertThat(result.getAssignedSalesman()).isSameAs(salesman);
    }

    @Test
    void deactivateThenActivateRoundTrips() {
        UUID id = UUID.randomUUID();
        Customer customer = new Customer();
        customer.setStatus(CustomerStatus.ACTIVE);
        when(customerRepository.findById(id)).thenReturn(Optional.of(customer));
        when(customerRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertThat(service.deactivate(id).getStatus()).isEqualTo(CustomerStatus.DEACTIVATED);
        assertThat(service.activate(id).getStatus()).isEqualTo(CustomerStatus.ACTIVE);
    }

    @Test
    void getByIdThrowsWhenMissing() {
        UUID id = UUID.randomUUID();
        when(customerRepository.findById(id)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(id)).isInstanceOf(ResourceNotFoundException.class);
    }
}
