import java.time.*;
import java.time.format.*;
import java.util.*;
import java.util.concurrent.*;
import javax.sound.sampled.*;

/**
 * Habit Streak Tracker
 * - Add habits with a specific time (accepts 12h or 24h flexible input)
 * - Reminder 10 minutes before the time (5-second beep)
 * - Mark habits as done (streak increases; resets if missed)
 * - Remove habits
 */
class Habit {
    String name;
    int streak;
    LocalDate lastCompletedDate;
    LocalTime targetTime;

    Habit(String name, LocalTime targetTime) {
        this.name = name;
        this.streak = 0;
        this.lastCompletedDate = null;
        this.targetTime = targetTime;
    }

    void markDone() {
        LocalDate today = LocalDate.now();

        if (lastCompletedDate == null) {
            streak = 1; // first time
        } else if (lastCompletedDate.plusDays(1).equals(today)) {
            streak++; // consecutive day → increase streak
        } else if (lastCompletedDate.equals(today)) {
            System.out.println("Already marked as done today!");
            return;
        } else {
            streak = 1; // missed a day → reset
        }

        lastCompletedDate = today;
        System.out.println(name + " marked done! Current streak: " + streak);
    }

    @Override
    public String toString() {
        String dateStr = (lastCompletedDate == null) ? "Never" : lastCompletedDate.toString();
        return name + " | Streak: " + streak + " | Last Done: " + dateStr
             + " | Time: " + HabitTracker.DISPLAY_FMT.format(targetTime);
    }
}

public class HabitTracker {
    private static final ArrayList<Habit> habits = new ArrayList<>();
    private static final Scanner sc = new Scanner(System.in);
    private static final ScheduledExecutorService scheduler = Executors.newScheduledThreadPool(1);

    // Display in clean format
    static final DateTimeFormatter DISPLAY_FMT =
            DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH);

    // Parsers that cover 12h and 24h formats
    private static final List<DateTimeFormatter> POSSIBLE_FORMATS = Arrays.asList(
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mm a").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("hh:mm a").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("Hmm").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("HH:mm").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("h:mma").toFormatter(Locale.ENGLISH),
            new DateTimeFormatterBuilder().parseCaseInsensitive().appendPattern("hh:mma").toFormatter(Locale.ENGLISH)
    );

    public static void main(String[] args) {
        while (true) {
            System.out.println("\n=== Habit Streak Tracker ===");
            System.out.println("1. Add Habit");
            System.out.println("2. View Habits");
            System.out.println("3. Mark Habit as Done");
            System.out.println("4. Remove Habit");
            System.out.println("5. Exit"); // ✅ Added option
            System.out.print("Choose option: ");
            if (!sc.hasNextInt()) {
                System.out.println("Invalid choice.");
                sc.nextLine();
                continue;
            }
            int choice = sc.nextInt();
            sc.nextLine(); // consume newline

            switch (choice) {
                case 1 -> addHabit();
                case 2 -> viewHabits();
                case 3 -> markHabitDone();
                case 4 -> {
                    scheduler.shutdownNow();
                    System.out.println("Goodbye!");
                    return;
                }
                case 5 -> removeHabit(); // ✅ New function
                default -> System.out.println("Invalid choice.");
            }
        }
    }

    private static void addHabit() {
        System.out.print("Enter habit name: ");
        String name = sc.nextLine();

        System.out.print("Enter time (e.g., 6:30 PM, 18:30, 06:30PM, etc.): ");
        String raw = sc.nextLine();

        LocalTime time;
        try {
            time = parseFlexibleTime(raw);
        } catch (Exception e) {
            System.out.println("Invalid time format. Try like 6:30 PM or 18:30.");
            return;
        }

        Habit habit = new Habit(name, time);
        habits.add(habit);
        scheduleReminder(habit);

        System.out.println("Habit added: " + habit);
    }

    private static void viewHabits() {
        if (habits.isEmpty()) {
            System.out.println("No habits found.");
            return;
        }
        System.out.println("\n--- Habits ---");
        for (int i = 0; i < habits.size(); i++) {
            System.out.println((i + 1) + ". " + habits.get(i));
        }
    }

    private static void markHabitDone() {
        if (habits.isEmpty()) {
            System.out.println("No habits found.");
            return;
        }
        viewHabits();
        System.out.print("Select habit number: ");
        if (!sc.hasNextInt()) {
            System.out.println("Invalid selection.");
            sc.nextLine();
            return;
        }
        int index = sc.nextInt() - 1;
        sc.nextLine();

        if (index >= 0 && index < habits.size()) {
            habits.get(index).markDone();
        } else {
            System.out.println("Invalid selection.");
        }
    }

    // ✅ Remove habit by number
    private static void removeHabit() {
        if (habits.isEmpty()) {
            System.out.println("No habits to remove.");
            return;
        }
        viewHabits();
        System.out.print("Select habit number to remove: ");
        if (!sc.hasNextInt()) {
            System.out.println("Invalid selection.");
            sc.nextLine();
            return;
        }
        int index = sc.nextInt() - 1;
        sc.nextLine();

        if (index >= 0 && index < habits.size()) {
            Habit removed = habits.remove(index);
            System.out.println("Removed habit: " + removed.name);
        } else {
            System.out.println("Invalid selection.");
        }
    }

    // Reminder 10 minutes before target time
    private static void scheduleReminder(Habit habit) {
        LocalDateTime now = LocalDateTime.now();
        LocalTime reminderLocalTime = habit.targetTime.minusMinutes(10);
        LocalDateTime reminderTime = LocalDateTime.of(LocalDate.now(), reminderLocalTime);

        if (reminderTime.isBefore(now)) {
            reminderTime = reminderTime.plusDays(1);
        }

        long delayMs = Duration.between(now, reminderTime).toMillis();

        scheduler.schedule(() -> {
            playBeep(5);
            System.out.println("\nReminder: '" + habit.name + "' at "
                    + DISPLAY_FMT.format(habit.targetTime) + "!");
            scheduleReminder(habit); // schedule again for tomorrow
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    // Parse time from many possible formats
    private static LocalTime parseFlexibleTime(String raw) {
        if (raw == null) throw new DateTimeParseException("null", "", 0);

        // Normalize input: remove non-breaking spaces, trim, uppercase
        String s = raw.replace('\u00A0', ' ').trim().toUpperCase();

        // Insert space before AM/PM if missing (e.g., 06:30PM → 06:30 PM)
        s = s.replaceAll("(?i)(\\d)(AM|PM)$", "$1 $2");

        // Try each format until one works
        for (DateTimeFormatter fmt : POSSIBLE_FORMATS) {
            try {
                return LocalTime.parse(s, fmt);
            } catch (DateTimeParseException ignored) {}
        }
        throw new DateTimeParseException("Invalid format", s, 0);
    }

    // Play simple beep for given seconds
    private static void playBeep(int seconds) {
        try {
            float sampleRate = 44100f;
            byte[] buf = new byte[1];
            AudioFormat af = new AudioFormat(sampleRate, 8, 1, true, false);
            SourceDataLine sdl = AudioSystem.getSourceDataLine(af);
            sdl.open(af);
            sdl.start();

            int totalSamples = (int) (seconds * sampleRate);
            for (int i = 0; i < totalSamples; i++) {
                double angle = i / (sampleRate / 440.0) * 2.0 * Math.PI; // 440Hz
                buf[0] = (byte) (Math.sin(angle) * 127.0);
                sdl.write(buf, 0, 1);
            }

            sdl.drain();
            sdl.stop();
            sdl.close();
        } catch (Exception e) {
            System.out.println("Could not play sound: " + e.getMessage());
        }
    }
}
