/*
 * Copyright (c) 2002-2026, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.unittree.web.action;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.unittree.business.unit.Unit;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.business.user.AdminUserHome;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;

/**
 * UnitUserSearchFields Test
 */
public class UnitUserSearchFieldsTest extends LuteceTestCase
{
    private static final int ID_USER = 987001;
    private static final int LEVEL_LOW = 3;

    /**
     * The search fields of a new session are built without request: the first request may be a sort or a page change (parameter "session")
     */
    @Test
    public void testFirstRequestOfSessionKeepingTheSearch( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "session", "session" );
        request.setParameter( "sorted_attribute_name", "firstName" );
        request.setParameter( "asc_sort", "true" );
        AdminUserUtils.registerAdminUser( request, new AdminUser( ) );

        Unit unit = new Unit( );
        unit.setIdUnit( Unit.ID_ROOT );
        Map<String, Object> model = new HashMap<>( );

        new UnitUserSearchFields( ).fillModelForUserSearchForm( new ArrayList<>( ), "jsp/admin/plugins/unittree/ManageUnits.jsp", request, model, unit );

        assertNotNull( model.get( "paginator" ) );
    }

    /**
     * The search kept in the session gives the users that the current user may see, with his present level
     */
    @Test
    public void testUsersOfTheKeptSearchFollowTheCurrentUser( ) throws AccessDeniedException
    {
        AdminUser listedUser = AdminUserHome.findUserByLogin( "admin" );
        AdminUser currentUser = new AdminUser( );
        currentUser.setUserId( ID_USER );
        MockHttpServletRequest requestSearch = new MockHttpServletRequest( );
        for ( String strCriterion : List.of( "search_access_code", "search_first_name", "search_last_name", "search_email" ) )
        {
            requestSearch.setParameter( strCriterion, "" );
        }
        requestSearch.setParameter( "search_status", "-1" );
        requestSearch.setParameter( "search_user_level", "-1" );
        AdminUserUtils.registerAdminUser( requestSearch, currentUser );
        UnitUserSearchFields searchFields = new UnitUserSearchFields( requestSearch );

        assertTrue( isListed( searchFields, listedUser, requestSearch ), "search of an administrator of all the levels" );
        assertTrue( isListed( searchFields, listedUser, getRequest( currentUser ) ), "kept search, same user" );

        AdminUser otherUser = new AdminUser( );
        otherUser.setUserId( ID_USER + 1 );
        otherUser.setUserLevel( LEVEL_LOW );
        assertFalse( isListed( searchFields, listedUser, getRequest( otherUser ) ), "another user, of a lower level" );

        assertTrue( isListed( searchFields, listedUser, getRequest( currentUser ) ), "the first user again" );

        AdminUser sameUser = new AdminUser( );
        sameUser.setUserId( ID_USER );
        sameUser.setUserLevel( LEVEL_LOW );
        assertFalse( isListed( searchFields, listedUser, getRequest( sameUser ) ), "the first user, whose level was changed" );
    }

    private static MockHttpServletRequest getRequest( AdminUser user )
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "session", "session" );
        AdminUserUtils.registerAdminUser( request, user );
        return request;
    }

    private static boolean isListed( UnitUserSearchFields searchFields, AdminUser listedUser, MockHttpServletRequest request ) throws AccessDeniedException
    {
        Unit unit = new Unit( );
        unit.setIdUnit( Unit.ID_ROOT );
        Map<String, Object> model = new HashMap<>( );

        searchFields.fillModelForUserSearchForm( List.of( listedUser ), "jsp/admin/plugins/unittree/ManageUnits.jsp", request, model, unit );

        return ( (List<?>) model.get( "listUsers" ) ).stream( ).anyMatch( user -> ( (AdminUser) user ).getUserId( ) == listedUser.getUserId( ) );
    }
}
