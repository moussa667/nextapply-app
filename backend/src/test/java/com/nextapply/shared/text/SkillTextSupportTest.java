package com.nextapply.shared.text;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SkillTextSupportTest {

    @Test
    void skillsLooselyMatchHandlesContainedTechnologyVariants() {
        assertTrue(SkillTextSupport.skillsLooselyMatch(".NET Core", "ASP.NET Core Web API"));
        assertTrue(SkillTextSupport.skillsLooselyMatch(".NET", "ASP.NET Core"));
        assertTrue(SkillTextSupport.skillsLooselyMatch("React", "React JS"));
    }

    @Test
    void skillsLooselyMatchAvoidsUnsafeShortSubstringMatches() {
        assertFalse(SkillTextSupport.skillsLooselyMatch("Go", "MongoDB"));
        assertFalse(SkillTextSupport.skillsLooselyMatch("C", "C#"));
    }
}
