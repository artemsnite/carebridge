package ru.mipt.carebridge.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import ru.mipt.carebridge.dto.CircleResponse;
import ru.mipt.carebridge.dto.CreateCircleRequest;
import ru.mipt.carebridge.entity.Circle;
import ru.mipt.carebridge.entity.CircleMember;
import ru.mipt.carebridge.entity.CircleRole;
import ru.mipt.carebridge.entity.User;
import ru.mipt.carebridge.exception.CircleNotFoundException;
import ru.mipt.carebridge.exception.InvalidTimeZoneException;
import ru.mipt.carebridge.exception.UserNotFoundException;
import ru.mipt.carebridge.repository.CircleMemberRepository;
import ru.mipt.carebridge.repository.CircleRepository;
import ru.mipt.carebridge.repository.UserRepository;

import java.time.DateTimeException;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;

@Service
public class CircleService {

    private final CircleRepository circleRepository;
    private final CircleMemberRepository circleMemberRepository;
    private final UserRepository userRepository;

    public CircleService(
            CircleRepository circleRepository,
            CircleMemberRepository circleMemberRepository,
            UserRepository userRepository
    ) {
        this.circleRepository = circleRepository;
        this.circleMemberRepository = circleMemberRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public CircleResponse createCircle(
            CreateCircleRequest request,
            String email
    ) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        String timeZone = request.getTimeZone();

        if (timeZone == null || timeZone.isBlank()) {
            timeZone = user.getTimeZone();
        } else {
            timeZone = timeZone.trim();
        }

        try {
            ZoneId.of(timeZone);
        } catch (DateTimeException exception) {
            throw new InvalidTimeZoneException();
        }

        Instant now = Instant.now();

        Circle circle = new Circle();
        circle.setId(UUID.randomUUID());
        circle.setName(request.getName().trim());
        circle.setCareRecipientName(
                request.getCareRecipientName().trim()
        );
        circle.setTimeZone(timeZone);
        circle.setCreatedBy(user.getId());
        circle.setCreatedAt(now);

        circle = circleRepository.save(circle);

        CircleMember member = new CircleMember();
        member.setCircleId(circle.getId());
        member.setUserId(user.getId());
        member.setRole(CircleRole.OWNER);
        member.setJoinedAt(now);

        circleMemberRepository.save(member);

        return CircleResponse.from(
                circle,
                CircleRole.OWNER,
                1
        );
    }

    @Transactional(readOnly = true)
    public List<CircleResponse> listCircles(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(UserNotFoundException::new);

        List<CircleMember> memberships =
                circleMemberRepository.findAllByUserId(user.getId());

        return memberships.stream()
                .map(member -> {
                    Circle circle = circleRepository
                            .findById(member.getCircleId())
                            .orElseThrow(CircleNotFoundException::new);;

                    int membersCount = Math.toIntExact(
                            circleMemberRepository.countByCircleId(
                                    circle.getId()
                            )
                    );

                    return CircleResponse.from(
                            circle,
                            member.getRole(),
                            membersCount
                    );
                })
                .toList();
    }
}