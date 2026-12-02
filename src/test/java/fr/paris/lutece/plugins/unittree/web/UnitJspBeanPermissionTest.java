/*
 * Copyright (c) 2002-2025, City of Paris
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
package fr.paris.lutece.plugins.unittree.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import fr.paris.lutece.plugins.unittree.business.unit.Unit;
import fr.paris.lutece.plugins.unittree.business.unit.UnitHome;
import fr.paris.lutece.plugins.unittree.service.unit.IUnitUserService;
import fr.paris.lutece.portal.business.rbac.RBAC;
import fr.paris.lutece.portal.business.rbac.RBACHome;
import fr.paris.lutece.portal.business.rbac.RBACRole;
import fr.paris.lutece.portal.business.user.AdminUser;
import fr.paris.lutece.portal.service.admin.AccessDeniedException;
import fr.paris.lutece.portal.service.security.ISecurityTokenService;
import fr.paris.lutece.portal.service.security.SecurityTokenService;
import fr.paris.lutece.test.AdminUserUtils;
import fr.paris.lutece.test.LuteceTestCase;
import fr.paris.lutece.test.mocks.MockHttpServletRequest;
import fr.paris.lutece.util.bean.BeanUtil;
import jakarta.inject.Inject;

/**
 * The unit written, its parent and the users added or moved are those whose permissions were checked
 */
public class UnitJspBeanPermissionTest extends LuteceTestCase
{
    private static final String ROLE = "junit_unit_permission";
    private static final int ID_MISSING_USER = 987654;

    private @Inject UnitJspBean _bean;
    private @Inject ISecurityTokenService _securityTokenService;
    private @Inject IUnitUserService _unitUserService;
    private final List<Integer> _listIdUnits = new ArrayList<>( );
    private final List<RBAC> _listRbac = new ArrayList<>( );
    private int _nIdUnitA;
    private int _nIdUnitB;

    @BeforeEach
    protected void createUnits( )
    {
        _nIdUnitA = createUnit( Unit.ID_ROOT, "junit_perm_a" );
        _nIdUnitB = createUnit( Unit.ID_ROOT, "junit_perm_b" );
    }

    @AfterEach
    protected void removeUnits( )
    {
        _listRbac.forEach( rbac -> RBACHome.remove( rbac.getRBACId( ) ) );
        for ( Unit unit : UnitHome.findAll( ) )
        {
            if ( unit.getCode( ).startsWith( "junit_perm" ) && !_listIdUnits.contains( unit.getIdUnit( ) ) )
            {
                _listIdUnits.add( 0, unit.getIdUnit( ) );
            }
        }
        _listIdUnits.forEach( UnitHome::remove );
    }

    private int createUnit( int nIdParent, String strCode )
    {
        Unit unit = new Unit( );
        unit.setIdParent( nIdParent );
        unit.setCode( strCode );
        unit.setLabel( strCode );
        unit.setDescription( strCode );
        int nId = UnitHome.create( unit );
        _listIdUnits.add( 0, nId );
        return nId;
    }

    private MockHttpServletRequest request( AdminUser user, String strJspToken ) throws AccessDeniedException
    {
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setMethod( "POST" );
        AdminUserUtils.registerAdminUserWithRight( request, user, UnitJspBean.RIGHT_MANAGE_UNITS );
        _bean.init( request, UnitJspBean.RIGHT_MANAGE_UNITS );
        request.setParameter( SecurityTokenService.PARAMETER_TOKEN, _securityTokenService.getToken( request, strJspToken ) );
        return request;
    }

    /**
     * U01-1, U01-3: the unit is populated with its editable fields only: no alias of its identifier or of its parent changes them (the
     * controllers then validate the bean, which needs a Bean Validation provider the test classpath does not have)
     */
    @Test
    public void testOnlyTheEditableFieldsArePopulated( )
    {
        Unit unit = UnitHome.findByPrimaryKey( _nIdUnitA );
        MockHttpServletRequest request = new MockHttpServletRequest( );
        request.setParameter( "idUnit", String.valueOf( _nIdUnitB ) );
        request.setParameter( "id_unit", String.valueOf( _nIdUnitB ) );
        request.setParameter( "id__unit", String.valueOf( _nIdUnitB ) );
        request.setParameter( "id_parent", String.valueOf( _nIdUnitB ) );
        request.setParameter( "idParent", String.valueOf( _nIdUnitB ) );
        request.setParameter( "label", "modified" );

        BeanUtil.populate( unit, request, Locale.FRENCH, UnitJspBean.UNIT_EDITABLE_FIELDS );

        assertEquals( _nIdUnitA, unit.getIdUnit( ) );
        assertEquals( Unit.ID_ROOT, unit.getIdParent( ) );
        assertEquals( "modified", unit.getLabel( ) );
    }

    /**
     * U01-4: moving a unit needs on the new parent the permission to create a sub unit
     */
    @Test
    public void testMoveNeedsCreateOnTheNewParent( ) throws AccessDeniedException
    {
        RBAC rbac = new RBAC( );
        rbac.setRoleKey( ROLE );
        rbac.setResourceTypeKey( Unit.RESOURCE_TYPE );
        rbac.setResourceId( String.valueOf( _nIdUnitA ) );
        rbac.setPermissionKey( RBAC.WILDCARD_PERMISSIONS_KEY );
        _listRbac.add( RBACHome.create( rbac ) );
        AdminUser user = new AdminUser( );
        user.setUserLevel( 1 );
        user.setRoles( Map.of( ROLE, new RBACRole( ROLE, ROLE ) ) );

        MockHttpServletRequest request = request( user, "jsp/admin/plugins/unittree/DoMoveSubTree.jsp" );
        request.setParameter( "idUnit", String.valueOf( _nIdUnitA ) );
        request.setParameter( "idUnitParent", String.valueOf( _nIdUnitB ) );

        _bean.doMoveSubTree( request );

        assertEquals( Unit.ID_ROOT, UnitHome.findByPrimaryKey( _nIdUnitA ).getIdParent( ) );
    }

    /**
     * U01-4: the move page offers as new parent only the units the move accepts (permission to create a sub unit); the others stay listed, to go
     * down to their sub units, but cannot be chosen
     */
    @Test
    public void testMovePageOffersOnlyTheParentsTheMoveAccepts( ) throws Exception
    {
        int nIdUnitC = createUnit( Unit.ID_ROOT, "junit_perm_c" );
        for ( int nIdUnit : new int [ ] { _nIdUnitA, nIdUnitC } )
        {
            RBAC rbac = new RBAC( );
            rbac.setRoleKey( ROLE );
            rbac.setResourceTypeKey( Unit.RESOURCE_TYPE );
            rbac.setResourceId( String.valueOf( nIdUnit ) );
            rbac.setPermissionKey( RBAC.WILDCARD_PERMISSIONS_KEY );
            _listRbac.add( RBACHome.create( rbac ) );
        }
        AdminUser user = new AdminUser( );
        user.setUserLevel( 1 );
        user.setRoles( Map.of( ROLE, new RBACRole( ROLE, ROLE ) ) );

        MockHttpServletRequest request = request( user, "jsp/admin/plugins/unittree/DoMoveSubTree.jsp" );
        request.setParameter( "idUnit", String.valueOf( _nIdUnitA ) );
        request.setParameter( "idUnitParent", String.valueOf( Unit.ID_ROOT ) );

        String strHtml = _bean.getMoveSubTree( request );

        assertTrue( isDisabledRadio( strHtml, _nIdUnitB ), "B: no permission to create under it" );
        assertFalse( isDisabledRadio( strHtml, nIdUnitC ), "C: the move accepts it" );
        assertFalse( strHtml.contains( "id=\"idUnitParent_" + _nIdUnitA + "\"" ), "the unit moved is not offered" );
    }

    private static boolean isDisabledRadio( String strHtml, int nIdUnit )
    {
        String strId = "id=\"idUnitParent_" + nIdUnit + "\"";
        int nIndex = strHtml.indexOf( strId );
        assertTrue( nIndex >= 0, "unit " + nIdUnit + " listed" );
        int nStart = strHtml.lastIndexOf( '<', nIndex );
        int nEnd = strHtml.indexOf( '>', nIndex );
        return strHtml.substring( nStart, nEnd ).contains( "disabled" );
    }

    /**
     * U01-5: a user that does not exist (or that the administrator may not manage) is not added
     */
    @Test
    public void testAddUsersRefusesAUserNotOffered( ) throws AccessDeniedException
    {
        MockHttpServletRequest request = request( new AdminUser( ), "jsp/admin/plugins/unittree/DoAddUsers.jsp" );
        request.setParameter( "idUnit", String.valueOf( _nIdUnitA ) );
        request.addParameter( "idUsers", "1" );
        request.addParameter( "idUsers", String.valueOf( ID_MISSING_USER ) );

        _bean.doAddUsers( request );

        assertFalse( _unitUserService.isUserInUnit( ID_MISSING_USER, _nIdUnitA ) );
        assertFalse( _unitUserService.isUserInUnit( 1, _nIdUnitA ), "nothing is added when one user of the list is refused" );
    }

    /**
     * U01-6: moving a user needs him to be a member of the source unit
     */
    @Test
    public void testMoveUserNeedsTheMembership( ) throws AccessDeniedException
    {
        AdminUser admin = new AdminUser( );
        MockHttpServletRequest request = request( admin, "jsp/admin/plugins/unittree/DoMoveUser.jsp" );
        request.setParameter( "idUnit", String.valueOf( _nIdUnitA ) );
        request.setParameter( "idSelectedUnit", String.valueOf( _nIdUnitA ) );
        request.setParameter( "idUser", "1" );

        _bean.doMoveUser( request );

        assertFalse( _unitUserService.isUserInUnit( 1, _nIdUnitA ) );
    }
}
