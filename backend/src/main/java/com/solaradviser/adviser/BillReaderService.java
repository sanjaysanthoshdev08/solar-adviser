package com.solaradviser.adviser;

import java.io.IOException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import com.solaradviser.common.ApiException;
import com.solaradviser.common.TooManyRequestsException;

/** Reads uploaded bills one by one. Nothing is stored: files and text are dropped after the response. */
@Service
public class BillReaderService {

    /**
     * The result for one file. status: read (some numbers found), partly (file read, few numbers found)
     * or failed (file could not be read; message says why).
     */
    public record BillReading(String fileName, String status, String method, BillFields fields,
                              List<String> found, String message) {}

    static final int MAX_FILES = 6;
    private static final long MAX_FILE_BYTES = 10L * 1024 * 1024;

    // OCR is heavy: at most this many files per visitor (IP) in the window. In-memory, per instance.
    private static final int MAX_FILES_PER_WINDOW = 30;
    private static final Duration WINDOW = Duration.ofMinutes(10);

    private final BillTextExtractor extractor;
    private final Map<String, Deque<Instant>> recent = new ConcurrentHashMap<>();

    public BillReaderService(BillTextExtractor extractor) {
        this.extractor = extractor;
    }

    public List<BillReading> read(List<MultipartFile> files, String clientIp) {
        if (files == null || files.isEmpty()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "NO_FILES", "Please choose at least one bill.");
        }
        if (files.size() > MAX_FILES) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TOO_MANY_FILES",
                    "Please upload at most " + MAX_FILES + " bills at a time.");
        }
        checkRate(clientIp, files.size());

        List<BillReading> results = new ArrayList<>();
        for (MultipartFile file : files) {
            results.add(readOne(file));
        }
        return results;
    }

    private BillReading readOne(MultipartFile file) {
        String name = file.getOriginalFilename() == null ? "bill" : file.getOriginalFilename();
        if (file.isEmpty()) {
            return failed(name, "This file is empty.");
        }
        if (file.getSize() > MAX_FILE_BYTES) {
            return failed(name, "This file is bigger than 10 MB. Please upload a smaller file.");
        }
        try {
            BillTextExtractor.Extracted extracted = extractor.extract(file.getBytes());
            BillParser.Result parsed = BillParser.parse(extracted.text());
            boolean gotMain = parsed.fields().units() != null;
            String message = gotMain
                    ? "Please check these numbers against your bill."
                    : "We could not find the units on this bill. Please type them from your bill.";
            return new BillReading(name, gotMain ? "read" : "partly", extracted.method(), parsed.fields(),
                    parsed.found(), message);
        } catch (BillTextExtractor.UnreadableFileException e) {
            return failed(name, e.getMessage());
        } catch (IOException e) {
            return failed(name, "This file could not be read.");
        }
    }

    private static BillReading failed(String name, String message) {
        return new BillReading(name, "failed", null,
                new BillFields(null, null, null, null, null, null, null, null), List.of(), message);
    }

    private void checkRate(String clientIp, int count) {
        Instant now = Instant.now();
        Deque<Instant> times = recent.computeIfAbsent(clientIp, k -> new ArrayDeque<>());
        synchronized (times) {
            while (!times.isEmpty() && times.peekFirst().isBefore(now.minus(WINDOW))) {
                times.pollFirst();
            }
            if (times.size() + count > MAX_FILES_PER_WINDOW) {
                long retryAfter = times.isEmpty() ? WINDOW.toSeconds()
                        : Math.max(1, Duration.between(now, times.peekFirst().plus(WINDOW)).toSeconds());
                throw new TooManyRequestsException("TOO_MANY_BILLS",
                        "You have uploaded many bills just now. Please try again in a few minutes.", retryAfter);
            }
            for (int i = 0; i < count; i++) {
                times.addLast(now);
            }
        }
    }
}
