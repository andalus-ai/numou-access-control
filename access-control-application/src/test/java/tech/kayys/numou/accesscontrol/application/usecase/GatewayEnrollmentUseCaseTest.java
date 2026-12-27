package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;
import java.security.MessageDigest;import java.security.KeyPairGenerator;import java.time.Clock;import java.time.Duration;import java.time.Instant;import java.time.ZoneOffset;import java.util.HexFormat;import java.util.Optional;import java.util.UUID;import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;import tech.kayys.numou.foundation.domain.tenant.TenantId;

class GatewayEnrollmentUseCaseTest {
 private static final Instant NOW=Instant.parse("2026-12-27T12:00:00Z");
 @Test void requiresProofAndAtomicallyConsumesChallengeBeforeTrustRegistration() throws Exception {
  var tenant=TenantId.of(UUID.randomUUID());var pair=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();byte[] spki=pair.getPublic().getEncoded();String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));byte[] nonce=new byte[32];new java.security.SecureRandom().nextBytes(nonce);String nonceDigest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));
  var stored=new java.util.concurrent.atomic.AtomicReference<GatewayEnrollmentChallenge>();var consumed=new AtomicBoolean();var registered=new AtomicBoolean();
  GatewayEnrollmentChallengeRepository challenges=new GatewayEnrollmentChallengeRepository(){public void insert(GatewayEnrollmentChallenge c){stored.set(c);}public Optional<GatewayEnrollmentChallenge> find(TenantId t,UUID id){return Optional.ofNullable(stored.get()).filter(c->c.tenantId().equals(t)&&c.id().equals(id));}public boolean consumeIfPending(TenantId t,UUID id,Instant at){if(consumed.get()||!stored.get().pendingAt(at))return false;consumed.set(true);return true;}};
  DeviceEnrollmentTransaction tx=new DeviceEnrollmentTransaction(){public <T>T execute(TenantId t,java.util.function.Supplier<T> work){return work.get();}};
  GatewayEnrollmentAuthorization auth=(t,o,g)->{assertEquals(tenant,t);assertEquals("operator:1",o);assertEquals("gateway-1",g);};
  GatewayKeyRegistry registry=new GatewayKeyRegistry(){public Optional<GatewayKeyTrustState> find(TenantId t,String g,String k){return Optional.empty();}public Optional<GatewayKeyTrustState> findForEvent(TenantId t,String g,String k,long gen){return Optional.empty();}public void register(TenantId t,String g,String k,long gen,String fp,String alg,byte[] key,Instant from,Instant until,String actor,String reason){assertTrue(consumed.get());assertArrayEquals(spki,key);registered.set(true);}public boolean transition(TenantId t,String g,String k,long gen,String old,String next,Instant at,String actor,String reason){return false;}};
  var material=new GatewayEnrollmentChallengeMaterial(nonce,"vault-ref:1",nonceDigest);
  var issue=new IssueGatewayEnrollmentChallenge(auth,(t,e)->material,challenges,tx,Duration.ofMinutes(2),Clock.fixed(NOW,ZoneOffset.UTC));
  var issued=issue.issue(new IssueGatewayEnrollmentChallenge.Command(tenant,"operator:1","gateway-1","key-1",1,fingerprint,"Ed25519",spki));
  var complete=new CompleteGatewayEnrollment(auth,challenges,(c,s)->true,registry,tx,Clock.fixed(NOW,ZoneOffset.UTC));
  complete.complete(new CompleteGatewayEnrollment.Command(tenant,"operator:1","gateway-1","key-1",issued.challengeId(),new byte[]{1,2,3}));
  assertTrue(consumed.get());assertTrue(registered.get());
  assertThrows(IllegalStateException.class,()->complete.complete(new CompleteGatewayEnrollment.Command(tenant,"operator:1","gateway-1","key-1",issued.challengeId(),new byte[]{1})));
 }
 @Test void rejectsInvalidProofWithoutConsumingChallengeOrRegisteringKey() throws Exception {
  var tenant=TenantId.of(UUID.randomUUID());var pair=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();byte[] spki=pair.getPublic().getEncoded();String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));byte[] nonce=new byte[32];String nonceDigest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));var stored=new java.util.concurrent.atomic.AtomicReference<GatewayEnrollmentChallenge>();var consumed=new AtomicBoolean();var registered=new AtomicBoolean();
  GatewayEnrollmentChallengeRepository challenges=new GatewayEnrollmentChallengeRepository(){public void insert(GatewayEnrollmentChallenge c){stored.set(c);}public Optional<GatewayEnrollmentChallenge> find(TenantId t,UUID id){return Optional.ofNullable(stored.get());}public boolean consumeIfPending(TenantId t,UUID id,Instant at){consumed.set(true);return true;}};
  DeviceEnrollmentTransaction tx=new DeviceEnrollmentTransaction(){public <T>T execute(TenantId t,java.util.function.Supplier<T> work){return work.get();}};
  var auth=(GatewayEnrollmentAuthorization)(t,o,g)->{};var issue=new IssueGatewayEnrollmentChallenge(auth,(t,e)->new GatewayEnrollmentChallengeMaterial(nonce,"vault-ref:2",nonceDigest),challenges,tx,Duration.ofMinutes(1),Clock.fixed(NOW,ZoneOffset.UTC));
  var issued=issue.issue(new IssueGatewayEnrollmentChallenge.Command(tenant,"operator:2","gateway-2","key-1",1,fingerprint,"Ed25519",spki));
  GatewayKeyRegistry registry=new GatewayKeyRegistry(){public Optional<GatewayKeyTrustState> find(TenantId t,String g,String k){return Optional.empty();}public Optional<GatewayKeyTrustState> findForEvent(TenantId t,String g,String k,long gen){return Optional.empty();}public void register(TenantId t,String g,String k,long gen,String fp,String alg,byte[] key,Instant from,Instant until,String actor,String reason){registered.set(true);}public boolean transition(TenantId t,String g,String k,long gen,String old,String next,Instant at,String actor,String reason){return false;}};
  var complete=new CompleteGatewayEnrollment(auth,challenges,(c,s)->false,registry,tx,Clock.fixed(NOW,ZoneOffset.UTC));
  assertThrows(SecurityException.class,()->complete.complete(new CompleteGatewayEnrollment.Command(tenant,"operator:2","gateway-2","key-1",issued.challengeId(),new byte[]{0})));
  assertFalse(consumed.get());assertFalse(registered.get());
 }
}
