# 소비자 함께 사기 방 — 정합성 모델 명세

> 상태: **정본**
>
> 결정 기록: [`table-change-decisions-eunseo.md`](table-change-decisions-eunseo.md)
> ERD: [`erd/consumer-together-buy.dbml`](erd/consumer-together-buy.dbml)

## 1. 범위와 용어

`group_buys`는 한 매장에서 한 상품을 함께 구매·수령하는 방이다. 총대는 방을 열고 방당 한 건의 PG 결제를 수행하며, 참여자들의 총대 계좌 이체는 뭉치장이 검증하지 않는 사후 정산이다.

| 용어 | 정본 의미 |
| --- | --- |
| PG 결제 승인 | PortOne 서버 재조회로 금액·주문 ID·상태가 일치해 확정된 총대 결제 |
| 송금 제출 (`SUBMITTED`) | 참여자가 송금했다고 스스로 신고한 상태 |
| 송금 확인 (`CONFIRMED`) | 총대가 해당 신고를 확인한 상태 |
| 잠금 | 확약과 금액 스냅샷이 끝나 참여·수량 변경을 막은 상태 |
| 매장 귀책 환불 | 매장 사정으로 운영자가 시작한 총대 PG 결제의 예외 환불 |

## 2. 데이터 소유권과 불변식

| 모델 | 소유권 / 불변식 |
| --- | --- |
| `group_buys` | 방의 단일 원장. 매장·총대·픽업 일정·모집 수량·방 상태를 보유한다. |
| `participation` | 방 참여와 `product_amount` 금액 스냅샷을 보유한다. 잠금 뒤 수량과 금액은 불변이다. |
| `payment_orders`, `payments` | 총대가 소유한 방당 한 건의 PG 주문·결제 결과를 보유한다. 개별 참가자 결제와 혼용하지 않는다. |
| `room_settlements` | 총대 계좌의 암호문·동의 스냅샷·마감·마스킹 상태를 보유한다. |
| `settlement_transfers` | 참여자별 예상 송금액과 신고/총대 확인 상태를 보유한다. PG 이체 검증으로 해석하지 않는다. |
| `room_pickups` | 방당 한 개의 총대 전용 QR 토큰과 단일 사용 이력을 보유한다. |
| `cs_tickets` | 신고와 운영 처리 기록이다. 별도 `fraud_reports`를 만들지 않는다. |
| 감사 이력 | 금융성 상태·금액·환불·정산의 이전/이후와 요청 맥락을 append-only로 보관한다. |

### 금액 규칙

1. 모든 금액은 원 단위 정수이며 부동소수점 연산을 사용하지 않는다.
2. 참여 생성·수량 변경은 방 행 잠금 안에서 `quantity`, `current_quantity`, `product_amount`를 함께 갱신한다.
3. 잠금 명령은 확정 참여자의 `product_amount`로 총대 PG 주문 금액과 `settlement_transfers.expected_amount`를 생성한다. 금액 스냅샷과 정산 이체 행은 하나의 트랜잭션으로 생성한다.
4. 잠금 후 상품 가격, 매장 상품 정보, 참여자 수량이 바뀌어도 결제·정산의 과거 스냅샷은 바뀌지 않는다.
5. 기존 `group_buys.order_status`는 이전 주문 관리 호환 값이다. 총대 단일 PG 흐름의 원장이나 상태 전이로 재사용하지 않으며, Contract 단계 전까지 읽기 호환 경계를 유지한다.

## 3. 상태 전이

### 3.1 방 (`group_buys`)

현재 `IN_PROGRESS`, `ACHIEVED`, `COMPLETED`, `FAILED`, `CLOSED`는 이전 공구 의미를 포함한다. 총대 단일 결제가 도입되기 전에는 아래 목표 상태를 Expand → Backfill → Switch → Contract 절차로 추가한다.

| 상태 | 진입 명령 | 허용되는 다음 상태 | 금지되는 변경 |
| --- | --- | --- | --- |
| `IN_PROGRESS` | 방 생성 | `ACHIEVED`, `FAILED`, `CLOSED` | 마감 후 참여·수량 변경 |
| `ACHIEVED` | 최소 수량 도달 | `LOCKED`, `IN_PROGRESS`, `FAILED`, `CLOSED` | 확약 마감 후 수량 변경 |
| `LOCKED` | 확약 종료·금액 스냅샷·총대 결제 주문 생성 | `PAYMENT_PENDING`, `CLOSED` | 참여·수량·가격·픽업 일정 변경 |
| `PAYMENT_PENDING` | 총대 결제 시작 | `PAID`, `LOCKED`, `REFUND_PENDING` | 다른 결제 주문 생성 |
| `PAID` | PortOne 서버 재조회 검증 성공 | `PICKUP_READY`, `REFUND_PENDING` | 결제 금액 변경 |
| `PICKUP_READY` | 픽업일 도래 | `COMPLETED`, `REFUND_PENDING` | QR 다중 사용 |
| `COMPLETED` | 총대 QR 사용 및 완료 조건 충족 | 없음 | 모든 금액·수량 변경 |
| `FAILED` / `CLOSED` | 모집 실패 / 허용된 종료 | 없음 또는 운영 환불 경로 | 참가·결제 |
| `REFUND_PENDING` | 매장 귀책 예외 환불 시작 | `REFUNDED` | 새 정산·QR 사용 |
| `REFUNDED` | PG 환불 서버 결과 재조회 성공 | 없음 | 재환불 |

상태 전이는 `RoomLifecycleCommandService`(도입 전에는 동등한 단일 명령 서비스)만 수행한다. HTTP 컨트롤러, PG 웹훅, 스케줄러는 요청을 검증한 뒤 이 명령 서비스에 위임한다. 전이에 실패한 웹훅·스케줄러는 이벤트 키를 남기고 재시도해도 중복 전이·중복 알림이 없어야 한다.

### 3.2 참여와 정산

- 참여 자체는 모집·확약·제외 상태만 보유한다. 이체 신고/확인 상태를 `ParticipationStatus`에 중복 저장하지 않는다.
- `SettlementTransfer`: `PENDING → SUBMITTED → CONFIRMED`, `PENDING|SUBMITTED → UNPAID`가 기본 전이다. `SUBMITTED → PENDING` 되돌리기는 총대만 사유와 감사 이력을 남기고 실행할 수 있다.
- 정산 마감은 미확인 이체를 `UNPAID`로 바꾸되, 이미 `CONFIRMED`인 행을 되돌리지 않는다. 배치 재실행은 조건부 갱신으로 멱등하다.

### 3.3 환불·CS·QR

- 매장 귀책 환불은 운영자 권한과 PG 재조회 결과가 필요하며, 참여자 개인 환불 행을 새로 만들지 않는다.
- CS 티켓은 환불·정산 상태를 직접 전이할 수 없다. 운영자가 별도 환불 명령을 실행하면 두 작업의 ID를 상호 참조한다.
- QR은 `active_from` 이전 조회·사용을 거부하고, 사용 명령은 `used_at is null` 조건부 갱신 한 번만 성공한다. 총대 외에는 QR 원문을 조회할 수 없다.

## 4. 보안·권한·감사

### 계좌 개인정보

- `room_settlements`의 계좌번호·예금주는 AES-GCM 암호문과 키 버전으로 보관한다. 복호화 값은 총대 또는 확정 참여자의 상세 조회에서만 일시적으로 사용한다.
- 목록, 로그, 예외, 이벤트, CS 메시지에는 은행명과 마스킹된 계좌만 사용한다.
- 제3자 제공 동의는 약관 버전, 동의 시각, 동의 주체를 함께 스냅샷한다. 동의 없는 계좌 공개는 금지한다.

### 감사 이력

결제에는 기존 `PaymentAuditLog`를 유지·확장한다. 그 밖의 방·정산·QR·환불에는 append-only 감사 원장을 둔다. 원장은 `subject_type`, `subject_id`, `group_buy_id`, `event_type`, `before_status`, `after_status`, `before_quantity`, `after_quantity`, `before_amount`, `after_amount`, `actor_user_id`, `actor_role`, `reason_code`, `request_id`, `occurred_at`을 필수로 보관한다. 민감 원문과 PG raw payload는 저장하지 않는다. 현재의 `PaymentAuditLog.rawPayload`는 새 기록 전에 민감 필드를 제거하고, 기존 원문은 열람 권한·보관 기간·파기 배치를 별도 마이그레이션으로 처리한다.

## 5. 동시성·멱등성·대사

1. 참여, 수량 변경, 잠금, 총대 결제 승인에는 `group_buys` 비관 잠금 또는 동일한 조건부 갱신을 사용한다. Redis 잠금은 보조 수단이다.
2. 총대 PG 주문은 `(group_buy_id, payment_mode)` 유니크 제약과 클라이언트 `Idempotency-Key`를 사용해 방당 하나만 만든다.
3. 웹훅은 PG 결제 ID 또는 provider event ID의 유니크 키로 dedupe하고, 항상 PG 서버 재조회 후 금액·주문 ID·결제 상태를 비교한다.
4. PG 성공 후 DB 반영 실패는 결제 대사 작업이 재조회해 같은 명령을 재처리한다. 외부 결제 성공을 DB 오류로 실패 처리하거나 중복 환불하지 않는다.
5. 스케줄러는 대상 상태 조건을 포함한 갱신, 처리 키, 감사 이벤트 유니크 키로 재실행 안전성을 보장한다.

## 6. API와 마이그레이션 계약

아래 API는 구현 브랜치에서만 `openapi.yaml`에 추가한다. 문서에 적었다는 이유로 미구현 엔드포인트를 공개 계약에 넣지 않는다.

| 영역 | 필수 계약 |
| --- | --- |
| 총대 결제 | 결제 주문 생성에 `Idempotency-Key`, 방 잠금 결과, 금액 스냅샷, 총대 권한 오류를 명시한다. |
| PG 콜백 | 외부 서명 검증·서버 재조회·중복 이벤트 무시를 내부 계약으로 수행하며 raw payload를 응답하지 않는다. |
| 정산 | 계좌 등록/조회, 송금 제출, 총대 확인·되돌리기, 마감·재알림을 분리하고 `SUBMITTED`를 입금 검증으로 표현하지 않는다. |
| QR 픽업 | 총대 전용 토큰 조회·사용과 참여자 수령 확인을 분리한다. |
| CS/환불 | CS 접수와 운영 환불 명령을 분리하고, 사유 코드·감사 ID를 반환한다. |

각 Flyway 변경은 Expand → Backfill → Switch → Contract 계획, 대사 SQL, 재실행 가능 배치, 롤백 경계를 PR에 포함한다. 마이그레이션은 기존 `V64`~`V70` 테이블을 재생성하지 않고 새 컬럼·인덱스·감사 테이블만 추가한다.

## 7. 출시 전 증명해야 할 테스트

- 동시 참여·수량 변경·취소·잠금에서 최대 수량을 초과하지 않는다.
- 중복 클라이언트 요청과 중복 웹훅에서 결제, 상태 전이, 알림, 감사 이력이 각각 한 번만 확정된다.
- 스케줄러 재실행에서 마감·미납·마스킹·알림이 중복되지 않는다.
- 비참여자와 미확정 참여자의 계좌 복호화 조회가 차단되고, 로그에 평문이 남지 않는다.
- 결제 뒤 가격 변경에도 참여·정산·PG 주문의 금액 스냅샷이 변하지 않는다.
- PG 성공 뒤 DB 실패를 재현한 뒤 대사 작업이 한 번만 정상 상태로 복구한다.
