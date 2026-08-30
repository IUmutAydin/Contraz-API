package com.founder.fileservice.exception.error.club;

import com.founder.fileservice.exception.error.FileException;
import com.founder.fileservice.exception.handler.BusinessErrorCodes;

public class ClubBannerNotFoundException extends FileException {

    public ClubBannerNotFoundException(Integer fileId) {
        super(BusinessErrorCodes.CLUB_BANNER_NOT_FOUND, "Club banner not found with id: " + fileId);
    }
}
