package com.vagcv.garage.audit;

/** Запис у БД без відомого користувача: ми відмовляємо, а не пишемо "нічийний" рядок. */
public class MissingAuditorException extends IllegalStateException {
    public MissingAuditorException() {
        super("No authenticated user in SecurityContext: refusing to write an unaudited change. "
                + "Background code must run under an explicit identity (SystemIdentity.runAs).");
    }
}
