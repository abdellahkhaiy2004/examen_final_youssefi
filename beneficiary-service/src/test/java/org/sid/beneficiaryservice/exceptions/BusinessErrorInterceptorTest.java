package org.sid.beneficiaryservice.exceptions;

import org.axonframework.commandhandling.CommandExecutionException;
import org.axonframework.commandhandling.GenericCommandMessage;
import org.axonframework.messaging.InterceptorChain;
import org.axonframework.messaging.Message;
import org.axonframework.messaging.responsetypes.ResponseTypes;
import org.axonframework.messaging.unitofwork.UnitOfWork;
import org.axonframework.modelling.command.AggregateNotFoundException;
import org.axonframework.queryhandling.GenericQueryMessage;
import org.axonframework.queryhandling.QueryExecutionException;
import org.junit.jupiter.api.Test;
import org.sid.commonapi.commands.DeleteBeneficiaryCommand;
import org.sid.commonapi.dtos.BeneficiaryResponse;
import org.sid.commonapi.queries.GetBeneficiaryByIdQuery;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class BusinessErrorInterceptorTest {

    private final BusinessErrorInterceptor interceptor = new BusinessErrorInterceptor();

    @Test
    void businessRuleViolationOfACommandGetsTheErrorCode() throws Exception {
        UnitOfWork<? extends Message<?>> unitOfWork = unitOfWorkOf(
                GenericCommandMessage.asCommandMessage(new DeleteBeneficiaryCommand("b-1")));
        InterceptorChain chain = failingChain(new IllegalStateException("Beneficiary b-1 has been deleted"));

        assertThatThrownBy(() -> interceptor.handle(unitOfWork, chain))
                .isInstanceOfSatisfying(CommandExecutionException.class, e -> {
                    assertThat(e).hasMessage("Beneficiary b-1 has been deleted");
                    assertThat(e.getDetails()).contains(BusinessErrorInterceptor.BUSINESS_RULE_VIOLATION);
                });
    }

    @Test
    void notFoundOfAQueryGetsTheNotFoundCode() throws Exception {
        UnitOfWork<? extends Message<?>> unitOfWork = unitOfWorkOf(new GenericQueryMessage<>(
                new GetBeneficiaryByIdQuery("ghost"), ResponseTypes.instanceOf(BeneficiaryResponse.class)));
        InterceptorChain chain = failingChain(new BeneficiaryNotFoundException("ghost"));

        assertThatThrownBy(() -> interceptor.handle(unitOfWork, chain))
                .isInstanceOfSatisfying(QueryExecutionException.class, e -> {
                    assertThat(e).hasMessage("Beneficiary not found: ghost");
                    assertThat(e.getDetails()).contains(BusinessErrorInterceptor.NOT_FOUND);
                });
    }

    @Test
    void unknownAggregateIsANotFound() {
        assertThat(BusinessErrorInterceptor.errorCodeOf(new AggregateNotFoundException("x", "The aggregate was not found")))
                .contains(BusinessErrorInterceptor.NOT_FOUND);
    }

    @Test
    void technicalErrorsAreLeftUntouched() throws Exception {
        UnitOfWork<? extends Message<?>> unitOfWork = unitOfWorkOf(
                GenericCommandMessage.asCommandMessage(new DeleteBeneficiaryCommand("b-1")));
        NullPointerException bug = new NullPointerException("bug");

        assertThatThrownBy(() -> interceptor.handle(unitOfWork, failingChain(bug))).isSameAs(bug);
    }

    @Test
    void successfulResultsArePassedThrough() throws Exception {
        UnitOfWork<? extends Message<?>> unitOfWork = unitOfWorkOf(
                GenericCommandMessage.asCommandMessage(new DeleteBeneficiaryCommand("b-1")));
        InterceptorChain chain = mock(InterceptorChain.class);
        when(chain.proceed()).thenReturn("b-1");

        assertThat(interceptor.handle(unitOfWork, chain)).isEqualTo("b-1");
    }

    @SuppressWarnings("unchecked")
    private static UnitOfWork<? extends Message<?>> unitOfWorkOf(Message<?> message) {
        UnitOfWork<Message<?>> unitOfWork = mock(UnitOfWork.class);
        doReturn(message).when(unitOfWork).getMessage();
        return unitOfWork;
    }

    private static InterceptorChain failingChain(Exception error) throws Exception {
        InterceptorChain chain = mock(InterceptorChain.class);
        when(chain.proceed()).thenThrow(error);
        return chain;
    }
}
