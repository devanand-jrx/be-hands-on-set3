package in.tdb.rooms.slots;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
public class FreeSlotController {

    private static final int WORKING_DAY_MINUTES = 540;

    private final FreeSlotService freeSlotService;

    public FreeSlotController(FreeSlotService freeSlotService) {
        this.freeSlotService = freeSlotService;
    }

    @GetMapping("/api/free-slots")
    public List<FreeSlot> commonFreeSlots(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam @Min(1) @Max(WORKING_DAY_MINUTES) int durationMinutes,
            @RequestParam @NotEmpty @Size(max = 100) List<@NotBlank @Email String> attendees) {
        Set<String> uniqueAttendees = new LinkedHashSet<>();
        attendees.forEach(email -> uniqueAttendees.add(email.strip().toLowerCase(Locale.ROOT)));
        return freeSlotService.commonFreeSlots(date, durationMinutes, uniqueAttendees);
    }
}
