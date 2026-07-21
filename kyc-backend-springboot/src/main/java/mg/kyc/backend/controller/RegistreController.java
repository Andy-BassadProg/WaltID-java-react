package mg.kyc.backend.controller;

import mg.kyc.backend.dto.RegistreEntry;
import mg.kyc.backend.service.RegistreService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** GET /api/registre?q=... — voir frontend/.../api/registre.js. */
@RestController
@RequestMapping("/api/registre")
public class RegistreController {

    private final RegistreService registreService;

    public RegistreController(RegistreService registreService) {
        this.registreService = registreService;
    }

    @GetMapping
    public List<RegistreEntry> lister(@RequestParam(name = "q", required = false, defaultValue = "") String q) {
        return registreService.lister(q);
    }
}
