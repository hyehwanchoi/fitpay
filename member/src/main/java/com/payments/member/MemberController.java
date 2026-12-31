package com.payments.member;

import com.payments.common.CurrentMember;
import com.payments.common.MemberPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/members")
class MemberController {

    private final MemberService service;

    MemberController(MemberService service) {
        this.service = service;
    }

    @PostMapping
    ResponseEntity<MemberResponse> join(@Valid @RequestBody JoinRequest request) {
        Member member =
                service.join(
                        new MemberService.JoinCommand(
                                request.email(),
                                request.password(),
                                request.name(),
                                request.readingLevel()));
        return ResponseEntity.created(URI.create("/api/v1/members/" + member.id()))
                .body(MemberResponse.from(member));
    }

    @GetMapping("/{id}")
    MemberResponse get(@CurrentMember MemberPrincipal me, @PathVariable long id) {
        me.requireSelf(id);
        return MemberResponse.from(service.get(id));
    }

    @PatchMapping("/{id}")
    MemberResponse change(
            @CurrentMember MemberPrincipal me,
            @PathVariable long id,
            @Valid @RequestBody ChangeRequest request) {
        me.requireSelf(id);
        return MemberResponse.from(
                service.change(
                        new MemberService.ChangeCommand(
                                id, request.name(), request.readingLevel(), request.version())));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@CurrentMember MemberPrincipal me, @PathVariable long id) {
        me.requireSelf(id);
        service.withdraw(id);
    }

    record ChangeRequest(
            @NotBlank @Size(max = 30) String name,
            @Min(1) @Max(6) int readingLevel,
            long version) {}

    record JoinRequest(
            @NotBlank @Size(max = 100) String email,
            @NotBlank @Size(min = 8, max = 64) String password,
            @NotBlank @Size(max = 30) String name,
            @Min(1) @Max(6) int readingLevel) {
        @Override
        public String toString() {
            return "JoinRequest[name=" + name + "]";
        }
    }

    record MemberResponse(Long id, String email, String name, int readingLevel, long version) {
        static MemberResponse from(Member m) {
            return new MemberResponse(
                    m.id(), m.email().toString(), m.name(), m.readingLevel(), m.version());
        }
    }
}
