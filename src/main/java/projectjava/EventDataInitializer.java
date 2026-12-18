package projectjava;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class EventDataInitializer implements CommandLineRunner {
	private final EventRepository eventRepository;

	public EventDataInitializer(EventRepository eventRepository) {
		this.eventRepository = eventRepository;
	}

	@Override
	public void run(String... args) {
		if (eventRepository.count() > 0) {
			return;
		}

		LocalDateTime now = LocalDateTime.now();
		eventRepository.saveAll(List.of(
				new Event("The Weeknd: After Hours Til Dawn", "Concerts", "DY Patil Stadium", "Mumbai",
						now.plusDays(12).withHour(19).withMinute(30), new BigDecimal("2499"),
						"https://images.unsplash.com/photo-1501386761578-eac5c94b800a?auto=format&fit=crop&w=1200&q=85",
						"An unforgettable night of stadium-sized anthems, spectacular visuals and all the hits you know by heart.",
						120, true),
				new Event("Sunburn Festival 2026", "Festivals", "Mahalaxmi Race Course", "Mumbai",
						now.plusDays(24).withHour(16).withMinute(0), new BigDecimal("3499"),
						"https://images.unsplash.com/photo-1459749411175-04bf5292ceea?auto=format&fit=crop&w=1200&q=85",
						"Three stages, world-class electronic music and one incredible weekend under the open sky.",
						120, true),
				new Event("Prateek Kuhad: Silhouettes Tour", "Concerts", "Phoenix Marketcity", "Bengaluru",
						now.plusDays(8).withHour(19).withMinute(0), new BigDecimal("1499"),
						"https://images.unsplash.com/photo-1516280440614-37939bbacd81?auto=format&fit=crop&w=1200&q=85",
						"An intimate live set filled with heartfelt lyrics, indie favourites and brand-new music.",
						120, false),
				new Event("The Great Indian Comedy Night", "Comedy", "NCPA, Nariman Point", "Mumbai",
						now.plusDays(5).withHour(20).withMinute(0), new BigDecimal("799"),
						"https://images.unsplash.com/photo-1585699324551-f6c309eedeca?auto=format&fit=crop&w=1200&q=85",
						"Get ready for a laugh-out-loud evening with some of India's sharpest stand-up comics.",
						120, false),
				new Event("Dune: Part Two — IMAX", "Movies", "PVR ICON, Andheri", "Mumbai",
						now.plusDays(2).withHour(18).withMinute(45), new BigDecimal("550"),
						"https://images.unsplash.com/photo-1489599849927-2ee91cede3ba?auto=format&fit=crop&w=1200&q=85",
						"Experience the epic sci-fi spectacle on the biggest screen with immersive IMAX sound.",
						120, false),
				new Event("Indian Super League: Mumbai City FC", "Sports", "Mumbai Football Arena", "Mumbai",
						now.plusDays(15).withHour(19).withMinute(30), new BigDecimal("999"),
						"https://images.unsplash.com/photo-1522778119026-d647f0596c20?auto=format&fit=crop&w=1200&q=85",
						"Feel every tackle, chant and goal as the Islanders take on their fiercest rivals.",
						120, false)));
	}
}
