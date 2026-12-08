package com.rentreceipt.service;

import com.rentreceipt.core.Masking;
import com.rentreceipt.domain.Receipt;
import com.rentreceipt.domain.RentDetails;
import com.rentreceipt.repo.ReceiptRepository;
import com.rentreceipt.repo.RentDetailsRepository;
import com.rentreceipt.web.ApiException;
import com.rentreceipt.web.Dtos;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Locale;

/**
 * Public verify page data. It shows what the app generated (masked) so HR can compare it with the paper.
 * It never claims the rent was paid: that comes from the landlord's signature and the payment reference.
 */
@Service
@RequiredArgsConstructor
public class VerifyService {

    private final ReceiptRepository receiptRepo;
    private final RentDetailsRepository rentRepo;

    public Dtos.VerifyResponse verify(String receiptNo) {
        String no = receiptNo == null ? "" : receiptNo.trim().toUpperCase(Locale.ROOT);
        Receipt r = receiptRepo.findByReceiptNo(no).orElseThrow(() -> ApiException.notFound("Receipt"));
        RentDetails rd = rentRepo.findById(r.getRentDetailsId()).orElseThrow(() -> ApiException.notFound("Receipt"));

        boolean integrityOk = ReceiptService.hash(rd, r).equals(r.getContentHash());
        String note = r.getStatus() == Receipt.Status.REPLACED
                ? "This receipt was replaced by a newer one. Ask the employee for the latest receipt."
                : "Details match what the app generated. The app does not confirm that rent was paid: check the "
                  + "landlord's signature or match the payment reference with the bank statement.";

        String amountSource = r.getAmountSource() == Receipt.AmountSource.AGREEMENT_MATCHED
                ? "Matches the uploaded rental agreement" : "Entered by the tenant";

        return new Dtos.VerifyResponse(r.getReceiptNo(), r.getStatus().name(), integrityOk,
                rd.getTenantName(), rd.getLandlordName(),
                rd.getLandlordPan() == null ? null : Masking.pan(rd.getLandlordPan()),
                ReceiptService.periodLabel(r), r.getAmount(), r.getPaymentMode().name(),
                r.getPaymentRef() == null ? null : Masking.reference(r.getPaymentRef()),
                amountSource, r.getGeneratedAt(), note);
    }
}
