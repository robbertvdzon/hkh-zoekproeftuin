package nl.vdzon.hkh.web;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/** De lokale bestandsserver opent dezelfde index als de statische hosting. */
@Controller
class PublicHome {
    @GetMapping({"/publiek", "/publiek/"})
    String open() {
        return "redirect:/publiek/index.html";
    }
}
