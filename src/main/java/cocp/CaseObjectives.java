package cocp;

/** Optional, deterministic guidance. No hidden truth or answer index is inspected. */
public final class CaseObjectives {
    public static String next(
            boolean body,
            boolean[] recovered,
            boolean[] verified,
            boolean[] talked,
            boolean solved) {
        if (solved)
            return "The case is closed. Review your reconstruction or start another investigation.";
        if (!body)
            return "Examine Daniel in the study. Record what you can see before deciding what happened.";
        for (int i = 0; i < 6; i++)
            if (recovered[i] && !verified[i])
                return "Reopen "
                        + WillowCase.TITLES[i]
                        + " with its number key and I. Read the details, then decide what the record establishes.";
        for (int i = 0; i < 6; i++)
            if (!verified[i])
                return "Find and examine the "
                        + WillowCase.TITLES[i]
                        + " record. The case-file tables are downstairs. Picking it up alone does not verify it.";
        for (int i = 0; i < 3; i++)
            if (!talked[i])
                return "Return to "
                        + WillowCase.NAMES[i]
                        + " and complete the three interview topics. Compare the account with your verified records.";
        return "Your required records are complete. Arrange your evidence connections, then return to a suspect when you are ready to present a case.";
    }
}
