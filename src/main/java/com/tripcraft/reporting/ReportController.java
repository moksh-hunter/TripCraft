package com.tripcraft.reporting;

import com.tripcraft.account.AccountPrincipal;
import java.io.IOException;
import java.util.Locale;
import java.util.concurrent.Semaphore;
import org.springframework.context.annotation.Profile;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@Profile({"mysql", "mysql-test"})
class ReportController {
    private final TravelReports reports;
    private final Semaphore downloads = new Semaphore(2);

    ReportController(TravelReports reports) {
        this.reports = reports;
    }

    @GetMapping("/trips/{trip}/reports/{type}")
    ResponseEntity<byte[]> report(@AuthenticationPrincipal AccountPrincipal account, @PathVariable long trip,
                                  @PathVariable String type) throws IOException {
        TravelReports.Type kind;
        try {
            kind = TravelReports.Type.valueOf(type.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException invalid) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        if (!downloads.tryAcquire()) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS);
        try {
            var data = reports.read(account.accountId(), trip, kind);
            var display = switch (kind) {
                case ITINERARY -> "Trip itinerary";
                case BUDGET -> "Trip budget";
                case SETTLEMENTS -> "Group settlement report";
                case SUMMARY -> "Complete travel summary";
            };
            String filename = "tripcraft-" + trip + "-" + kind.name().toLowerCase(Locale.ROOT) + ".pdf";
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_PDF)
                    .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment().filename(filename).build().toString())
                    .body(ReportPdf.render(display, data));
        } finally {
            downloads.release();
        }
    }
}
