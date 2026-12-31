package com.payments.architecture;

import static com.tngtech.archunit.base.DescribedPredicate.alwaysTrue;
import static com.tngtech.archunit.core.domain.JavaClass.Predicates.simpleNameEndingWith;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.junit.AnalyzeClasses;
import com.tngtech.archunit.junit.ArchTest;
import com.tngtech.archunit.lang.ArchRule;

@AnalyzeClasses(packages = "com.payments", importOptions = ImportOption.DoNotIncludeTests.class)
class HexagonalArchitectureTest {

    @ArchTest
    static final ArchRule domain은_바깥_기술을_모른다 =
            noClasses()
                    .that()
                    .resideInAPackage("..domain..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAnyPackage(
                            "org.springframework..",
                            "jakarta.persistence..",
                            "java.sql..",
                            "com.fasterxml..",
                            "tools.jackson..");

    @ArchTest
    static final ArchRule application은_adapter를_모른다 =
            noClasses()
                    .that()
                    .resideInAPackage("..application..")
                    .should()
                    .dependOnClassesThat()
                    .resideInAPackage("..adapter..");

    @ArchTest
    static final ArchRule 컨텍스트끼리_직접_부르지_않는다 =
            slices().matching("com.payments.(member|product|order|payment|wallet|settlement)..")
                    .should()
                    .notDependOnEachOther()
                    .ignoreDependency(simpleNameEndingWith("ModuleAdapter"), alwaysTrue());

    @ArchTest
    static final ArchRule 트랜잭션은_Service에만_붙인다 =
            methods()
                    .that()
                    .areAnnotatedWith("org.springframework.transaction.annotation.Transactional")
                    .should()
                    .beDeclaredInClassesThat()
                    .haveSimpleNameEndingWith("Service");
}
