package com.medflow.security.principal;

import com.medflow.common.exception.BusinessException;
import com.medflow.common.exception.ErrorCode;
import com.medflow.user.entity.User;
import com.medflow.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserPrincipalService implements UserDetailsService {

    // 회원 조회 Repository
    private final UserRepository userRepository;

    // 이메일로 회원 조회
    @Override
    public UserDetails loadUserByUsername(String email) {

        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessException(ErrorCode.USER_NOT_FOUND));

        // User 엔티티를 Security에서 사용할 UserPrincipal로 변환
        return UserPrincipal.from(user);
    }

    // Access Token 인증 시 활성 회원만 조회
    public UserPrincipal loadActiveUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .filter(User::isActive)
                .orElseThrow(() -> new BusinessException(ErrorCode.AUTH_UNAUTHORIZED));

        return UserPrincipal.from(user);
    }
}
