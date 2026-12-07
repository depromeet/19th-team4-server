package com.saju.app.domain

import org.springframework.boot.autoconfigure.SpringBootApplication

/**
 * `@DataJpaTest`가 찾는 설정 클래스. core:domain에는 실행 클래스가 없어서 테스트에만 둔다.
 * Entity와 Repository는 이 패키지(`com.saju.app.domain`) 아래에서 찾는다.
 */
@SpringBootApplication
class DomainTestApplication
