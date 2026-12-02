package io.github.ra1nyy13.cocktailmaster.domain.error

import io.github.ra1nyy13.cocktailmaster.domain.validation.ValidationIssue

internal fun invalidInput(vararg issues: ValidationIssue): DomainResult.Failure =
    DomainResult.Failure(DomainError.Validation(issues.toList()))
