package nl.vdzon.hkh.web;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/** Alleen de lokale bestandsserver. Geen database, modellen of bedrijfslogica. */
@SpringBootApplication
public class Web {
    public static void main(String[] args) {
        SpringApplication.run(Web.class, args);
    }
}
