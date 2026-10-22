package com.medicalvalley.server.security;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class NewPasswordPolicyTest {
    @Test void unicodeLengthIsCodepointsAndNeverTruncatedOrNormalized() {
        for(int count:new int[]{15,128}) {
            String password="🙂".repeat(count);
            assertSame(password,NewPasswordPolicy.require(password,"account"));
        }
        for(int count:new int[]{14,129}) assertThrows(IllegalArgumentException.class,()->NewPasswordPolicy.require("🙂".repeat(count),null));
        String decomposed="e\u0301".repeat(8);
        assertSame(decomposed,NewPasswordPolicy.require(decomposed,null));
        assertEquals("A long pass phrase",NewPasswordPolicy.require("A long pass phrase",null));
    }
    @Test void rejectsLengthValidCommonPasswordsAccountAndEdgeWhitespace() {
        for(String password:new String[]{"passwordpassword","123456789012345","ADMINADMINADMIN","this-account-is-long","  new long password","new long password  ","\u2003new long password","new long password\u2003","\u00a0new long password","new long password\ufeff"}) {
            assertThrows(IllegalArgumentException.class,()->NewPasswordPolicy.require(password,"THIS-ACCOUNT-IS-LONG"));
        }
        assertThrows(IllegalArgumentException.class,()->NewPasswordPolicy.require(null,null));
    }
    @Test void existingWeakPasswordsAndLegacyWhitespaceStillMatchAndUpgrade() {
        var hasher=new PasswordHasher();
        for(String old:new String[]{"123456"," old ","x".repeat(140)}) {
            assertTrue(hasher.matches(old,old));
            assertTrue(hasher.needsUpgrade(old));
            assertTrue(hasher.matches(old,hasher.hash(old)));
        }
    }
}
