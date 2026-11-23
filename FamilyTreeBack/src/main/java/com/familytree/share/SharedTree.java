package com.familytree.share;

import com.familytree.link.TreeLinks;
import com.familytree.person.PersonResponse;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public record SharedTree(String name, boolean passwordRequired, List<PersonResponse> persons, TreeLinks links) {
}
