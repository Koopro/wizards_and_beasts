package at.koopro.wizardsandbeasts.client.currency.state;

import at.koopro.wizardsandbeasts.network.currency.BankStatementS2CPayload;
import org.jspecify.annotations.NullMarked;

import java.util.List;

/** The last statement the bank sent, newest line first. */
@NullMarked
public final class ClientBankStatementState {

    private static List<BankStatementS2CPayload.Line> lines = List.of();

    private ClientBankStatementState() {}

    public static void load(List<BankStatementS2CPayload.Line> received) {
        lines = List.copyOf(received);
    }

    public static List<BankStatementS2CPayload.Line> lines() {
        return lines;
    }
}
