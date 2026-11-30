package kr.co.deepple.auth.application;

import java.time.Instant;
import kr.co.deepple.auth.application.dto.AdminLoginRequest;
import kr.co.deepple.auth.application.dto.AdminLoginResponse;
import kr.co.deepple.auth.application.dto.AdminMeResponse;
import kr.co.deepple.auth.application.dto.AdminSignupRequest;
import kr.co.deepple.auth.application.dto.AdminSignupResponse;
import kr.co.deepple.auth.application.port.out.AdminRepository;
import kr.co.deepple.auth.application.port.out.TokenProvider;
import kr.co.deepple.auth.domain.Admin;
import kr.co.deepple.auth.domain.AuthErrorCode;
import kr.co.deepple.auth.domain.Email;
import kr.co.deepple.auth.domain.Password;
import kr.co.deepple.auth.domain.PasswordHasher;
import kr.co.deepple.auth.domain.TokenOwner;
import kr.co.deepple.common.enums.Role;
import kr.co.deepple.common.exception.DeeppleException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminAuthService {

  private final AdminRepository adminRepository;
  private final PasswordHasher passwordHasher;
  private final TokenProvider tokenProvider;
  private final RefreshTokenService refreshTokenService;

  @Transactional
  public AdminSignupResponse signup(AdminSignupRequest request) {
    validateEmailUniqueness(request.email());
    Admin newAdmin = createAdmin(request);
    log.atInfo().addKeyValue("adminId", newAdmin.getId()).log("관리자 가입 신청");
    return AdminAuthMapper.toSignupResponse(newAdmin);
  }

  @Transactional
  public AdminLoginResponse login(AdminLoginRequest request) {
    Admin admin = findAdminByEmail(request.email());
    admin.matchPassword(request.password(), passwordHasher);
    validateApproved(admin);

    log.atInfo().addKeyValue("adminId", admin.getId()).log("관리자 로그인");
    return issueTokens(admin);
  }

  @Transactional(readOnly = true)
  public AdminLoginResponse refresh(String refreshToken) {
    TokenOwner owner = refreshTokenService.consume(refreshToken);
    if (!owner.isAdmin()) {
      throw new DeeppleException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    Admin admin =
        adminRepository
            .findById(owner.id())
            .filter(found -> !found.isDeleted() && found.isApproved())
            .orElse(null);
    if (admin == null) {
      refreshTokenService.revokeAll(owner);
      throw new DeeppleException(AuthErrorCode.INVALID_REFRESH_TOKEN);
    }

    return issueTokens(admin);
  }

  public void logout(String refreshToken) {
    refreshTokenService.revoke(refreshToken);
  }

  private AdminLoginResponse issueTokens(Admin admin) {
    Role role = admin.getTokenRole();
    String accessToken = tokenProvider.createAccessToken(admin.getId(), role, Instant.now());
    String refreshToken = refreshTokenService.issue(new TokenOwner(admin.getId(), role));
    return AdminAuthMapper.toLoginResponse(accessToken, refreshToken);
  }

  private void validateEmailUniqueness(String email) {
    adminRepository
        .findByEmail(Email.from(email))
        .ifPresent(admin -> {
          throw new DeeppleException(AuthErrorCode.ADMIN_EMAIL_ALREADY_EXISTS);
        });
  }

  private Admin createAdmin(AdminSignupRequest request) {
    Password password = Password.fromRaw(request.password(), passwordHasher);
    Admin newAdmin = AdminAuthMapper.toAdmin(request, password);
    try {
      // 같은 이메일로 동시에 가입하면 위의 중복 확인을 둘 다 통과할 수 있어, 유니크 제약 위반도 중복으로 알린다.
      return adminRepository.saveAndFlush(newAdmin);
    } catch (DataIntegrityViolationException e) {
      throw new DeeppleException(
          AuthErrorCode.ADMIN_EMAIL_ALREADY_EXISTS,
          AuthErrorCode.ADMIN_EMAIL_ALREADY_EXISTS.getMessage(),
          e);
    }
  }

  @Transactional(readOnly = true)
  public AdminMeResponse getMe(long adminId) {
    return adminRepository
        .findById(adminId)
        .filter(admin -> !admin.isDeleted())
        .map(AdminAuthMapper::toMeResponse)
        .orElseThrow(
            () -> new DeeppleException(AuthErrorCode.ADMIN_NOT_FOUND, "adminId=" + adminId));
  }

  private Admin findAdminByEmail(String email) {
    return adminRepository
        .findByEmail(Email.from(email))
        .filter(admin -> !admin.isDeleted())
        .orElseThrow(
            () -> new DeeppleException(AuthErrorCode.INVALID_CREDENTIALS, "존재하지 않는 관리자입니다."));
  }

  private void validateApproved(Admin admin) {
    if (!admin.isApproved()) {
      throw new DeeppleException(AuthErrorCode.ADMIN_NOT_APPROVED, "adminId=" + admin.getId());
    }
  }
}
