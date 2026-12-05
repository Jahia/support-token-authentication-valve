package org.jahia.community.token.valve;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Date;
import java.util.Iterator;
import javax.jcr.InvalidItemStateException;
import org.jahia.community.token.SupportTokenConstants;
import org.jahia.services.content.JCRNodeIteratorWrapper;
import org.jahia.services.content.JCRNodeWrapper;
import org.jahia.services.content.JCRPropertyWrapper;
import org.jahia.services.content.JCRSessionWrapper;
import org.jahia.services.pwd.PasswordService;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

/**
 * Token matching over a user's token history: a token signs in once by default, and a token
 * issued for a site signs in on that site.
 */
public class SupportTokenUseTest {

    private static final String USER_PATH = "/users/hj/di/ac/penny";
    private static final String TOKEN = "11111111-2222-4333-8444-555555555555";
    private static final String HASH = "$2a$10$abcdefghijklmnopqrstuv";

    private final SupportTokenAuthenticationValve valve = new SupportTokenAuthenticationValve();
    private MockedStatic<PasswordService> passwordServiceStatic;
    private JCRSessionWrapper session;

    @Before
    public void setUp() {
        PasswordService passwordService = mock(PasswordService.class);
        when(passwordService.matches(TOKEN, HASH)).thenReturn(true);
        passwordServiceStatic = Mockito.mockStatic(PasswordService.class);
        passwordServiceStatic.when(PasswordService::getInstance).thenReturn(passwordService);
        session = mock(JCRSessionWrapper.class);
    }

    @After
    public void tearDown() {
        passwordServiceStatic.close();
    }

    private JCRNodeWrapper tokenNode(String siteKey) throws Exception {
        JCRNodeWrapper node = mock(JCRNodeWrapper.class);
        JCRPropertyWrapper hash = mock(JCRPropertyWrapper.class);
        when(hash.getString()).thenReturn(HASH);
        when(node.hasProperty(SupportTokenConstants.PROP_TOKEN)).thenReturn(true);
        when(node.getProperty(SupportTokenConstants.PROP_TOKEN)).thenReturn(hash);
        JCRPropertyWrapper expiration = mock(JCRPropertyWrapper.class);
        when(expiration.getDecimal()).thenReturn(BigDecimal.valueOf(60));
        when(node.hasProperty(SupportTokenConstants.PROP_EXPIRATION)).thenReturn(true);
        when(node.getProperty(SupportTokenConstants.PROP_EXPIRATION)).thenReturn(expiration);
        when(node.getCreationDateAsDate()).thenReturn(new Date());
        if (siteKey != null) {
            JCRPropertyWrapper site = mock(JCRPropertyWrapper.class);
            when(site.getString()).thenReturn(siteKey);
            when(node.hasProperty(SupportTokenConstants.PROP_SITE_KEY)).thenReturn(true);
            when(node.getProperty(SupportTokenConstants.PROP_SITE_KEY)).thenReturn(site);
        }
        return node;
    }

    private void userWithTokens(JCRNodeWrapper... tokens) throws Exception {
        JCRNodeWrapper user = mock(JCRNodeWrapper.class);
        JCRNodeWrapper history = mock(JCRNodeWrapper.class);
        when(session.getNode(USER_PATH)).thenReturn(user);
        when(user.hasNode(SupportTokenConstants.NODE_NAME_TOKEN_HISTORY)).thenReturn(true);
        when(user.getNode(SupportTokenConstants.NODE_NAME_TOKEN_HISTORY)).thenReturn(history);
        when(history.getNodes()).thenAnswer(inv -> iteratorOver(tokens));
    }

    private static JCRNodeIteratorWrapper iteratorOver(JCRNodeWrapper... tokens) {
        Iterator<JCRNodeWrapper> it = Arrays.asList(tokens).iterator();
        JCRNodeIteratorWrapper iterator = mock(JCRNodeIteratorWrapper.class);
        when(iterator.hasNext()).thenAnswer(inv -> it.hasNext());
        when(iterator.next()).thenAnswer(inv -> it.next());
        return iterator;
    }

    @Test
    public void matchToken_singleUse_removesTheTokenThatSignedIn() throws Exception {
        JCRNodeWrapper token = tokenNode(null);
        userWithTokens(token);

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, null, true)).isTrue();

        verify(token).remove();
        verify(session).save();
    }

    @Test
    public void matchToken_reusable_keepsTheToken() throws Exception {
        JCRNodeWrapper token = tokenNode(null);
        userWithTokens(token);

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, null, false)).isTrue();

        verify(token, never()).remove();
        verify(session, never()).save();
    }

    @Test
    public void matchToken_removalNotSaved_doesNotSignIn() throws Exception {
        userWithTokens(tokenNode(null));
        doThrow(new InvalidItemStateException("already removed")).when(session).save();

        // verifyPassword turns this repository error into a refused login.
        assertThatThrownBy(() -> valve.matchToken(session, USER_PATH, TOKEN, null, true))
                .isInstanceOf(InvalidItemStateException.class);
    }

    @Test
    public void matchToken_otherValue_keepsTheToken() throws Exception {
        JCRNodeWrapper token = tokenNode(null);
        userWithTokens(token);

        assertThat(valve.matchToken(session, USER_PATH, "aaaaaaaa-bbbb-4ccc-8ddd-eeeeeeeeeeee", null, true)).isFalse();

        verify(token, never()).remove();
    }

    @Test
    public void matchToken_tokenIssuedForSite_signsInOnThatSite() throws Exception {
        userWithTokens(tokenNode("digitall"));

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, "digitall", false)).isTrue();
    }

    @Test
    public void matchToken_tokenIssuedForSite_doesNotSignInElsewhere() throws Exception {
        JCRNodeWrapper token = tokenNode("digitall");
        userWithTokens(token);

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, "luxe", true)).isFalse();
        assertThat(valve.matchToken(session, USER_PATH, TOKEN, null, true)).isFalse();

        verify(token, never()).remove();
    }

    @Test
    public void matchToken_tokenIssuedWithoutSite_signsInOnAnySite() throws Exception {
        userWithTokens(tokenNode(null));

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, "luxe", false)).isTrue();
    }

    @Test
    public void matchToken_userWithoutHistory_doesNotSignIn() throws Exception {
        JCRNodeWrapper user = mock(JCRNodeWrapper.class);
        when(session.getNode(USER_PATH)).thenReturn(user);
        when(user.hasNode(anyString())).thenReturn(false);

        assertThat(valve.matchToken(session, USER_PATH, TOKEN, null, true)).isFalse();
    }

    @Test
    public void singleUse_isTheDefault() {
        assertThat(new SupportTokenAuthenticationValve().isSingleUse()).isTrue();
        valve.applyConfig(null);
        assertThat(valve.isSingleUse()).isTrue();
    }

    @Test
    public void singleUse_canBeTurnedOff() {
        SupportTokenAuthenticationValve.Config config = mock(SupportTokenAuthenticationValve.Config.class);
        when(config.singleUse()).thenReturn(false);

        valve.applyConfig(config);

        assertThat(valve.isSingleUse()).isFalse();
    }
}
