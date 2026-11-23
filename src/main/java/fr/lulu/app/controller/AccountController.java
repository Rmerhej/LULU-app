package fr.lulu.app.controller;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import fr.lulu.app.exception.PasswordChangeException;
import fr.lulu.app.security.AccountService;

/** Page « Mon compte » : changer son mot de passe. */
@Controller
@RequestMapping("/compte")
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @GetMapping
    public String show(Authentication authentication, Model model) {
        model.addAttribute("username", authentication.getName());
        return "compte";
    }

    @PostMapping("/mot-de-passe")
    public String changePassword(@RequestParam("actuel") String current,
                                 @RequestParam("nouveau") String newPassword,
                                 @RequestParam("confirmation") String confirmation,
                                 RedirectAttributes redirectAttributes) {
        try {
            accountService.changePassword(current, newPassword, confirmation);
            redirectAttributes.addFlashAttribute("successMessage", "Votre mot de passe a été changé.");
        } catch (PasswordChangeException e) {
            redirectAttributes.addFlashAttribute("errorMessage", e.getMessage());
        }
        return "redirect:/compte";
    }
}
