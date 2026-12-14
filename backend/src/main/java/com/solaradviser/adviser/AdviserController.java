package com.solaradviser.adviser;

import java.util.List;

import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

/** Solar Adviser page: read bills, list districts and appliances, and give advice. Open to everyone. */
@RestController
@RequestMapping("/api/v1/adviser")
public class AdviserController {

    /** What the page needs to draw its questions. ocrAvailable: whether photos of bills can be read. */
    public record Options(List<String> districts, List<Appliances.Appliance> appliances, boolean ocrAvailable,
                          int maxFiles) {}

    private final BillReaderService billReader;
    private final BillTextExtractor extractor;
    private final SolarDataService solarData;
    private final AdviceService adviceService;
    private final ProductMatcher productMatcher;

    public AdviserController(BillReaderService billReader, BillTextExtractor extractor, SolarDataService solarData,
                             AdviceService adviceService, ProductMatcher productMatcher) {
        this.billReader = billReader;
        this.extractor = extractor;
        this.solarData = solarData;
        this.adviceService = adviceService;
        this.productMatcher = productMatcher;
    }

    @GetMapping("/options")
    public Options options() {
        return new Options(solarData.districtNames(), Appliances.ALL, extractor.ocrAvailable(),
                BillReaderService.MAX_FILES);
    }

    /** Upload 1-6 bills (PDF, JPG or PNG) as multipart field "files". Nothing is saved. */
    @PostMapping(path = "/bills", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public List<BillReaderService.BillReading> readBills(@RequestPart(name = "files", required = false) List<MultipartFile> files,
                                                         HttpServletRequest http) {
        return billReader.read(files, http.getRemoteAddr());
    }

    @PostMapping("/advice")
    public AdviceResponse advice(@Valid @RequestBody AdviceRequest request) {
        return productMatcher.attach(adviceService.advise(request));
    }
}
